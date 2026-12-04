package app.ports.launcher.dados

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import app.ports.core.Aparelho
import app.ports.core.AppMulti
import app.ports.core.Arquivo
import app.ports.core.Atualizacao
import app.ports.core.Emulador
import app.ports.core.Estado
import app.ports.core.Fatos
import app.ports.core.Nivel
import app.ports.core.Nota
import app.ports.core.Paleta
import app.ports.core.Plataformas
import app.ports.core.Port
import app.ports.core.PortNaTela
import app.ports.core.Prontidao
import app.ports.core.Tamanhos
import app.ports.core.Titulo
import app.ports.core.Validade
import app.ports.core.Vereditos
import app.ports.core.Versoes
import app.ports.core.Vr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * A porta de entrada da tela: catálogo, veredito e estado de cada recomp,
 * instalação, abertura, remoção e capas. Uma instância por processo.
 *
 * Duas chaves: o `id` é da recomp (um jogo numa recomp); a `unidade` é do APK
 * que se instala. Só diferem nos apps de vários jogos, em que 153 recomps
 * dividem um APK.
 */
class Repositorio(contexto: Context) {
    private val app = contexto.applicationContext
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val online = CatalogoOnline(app)
    private val android = CatalogoAndroid(app)
    private val releases = GitHubReleases(app)
    private val pacotes = Pacotes(app)
    private val instalador = Instalador(app)
    private val capasSgdb = Capas(app)
    private val uso = app.getSharedPreferences("uso", Context.MODE_PRIVATE)
    private val notas = app.getSharedPreferences("notas", Context.MODE_PRIVATE)
    private val meus = app.getSharedPreferences("meus", Context.MODE_PRIVATE)
    val ajustes = Ajustes(app)

    /** Carregador de imagens (a UI usa `imagens.carregar(url, largura)`). */
    val imagens = Imagens(app)

    val aparelho: Aparelho = run {
        val mem = ActivityManager.MemoryInfo()
        (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
        Aparelho(Build.MODEL, Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS.toList(), Vereditos.ramNominal(mem.totalMem))
    }

    private val _estado = MutableStateFlow<EstadoCatalogo>(EstadoCatalogo.Carregando)
    val estado: StateFlow<EstadoCatalogo> = _estado.asStateFlow()

    /** Só o que a tela não mostra sozinha: falhas. */
    private val _avisos = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val avisos: SharedFlow<String> = _avisos.asSharedFlow()

    private val atualizacao = Mutex()
    private val lock = Any()
    private var base: List<Port> = emptyList()
    private var dados = CatalogoAndroid.Dados(emptyMap(), emptyList(), null)
    private var atualizadoEm: String? = null
    private var doCache = false
    private val releasesNovas = HashMap<String, Release>() // por unidade, vindas do GitHub
    private val capas = HashMap<String, String>()
    private val capasPedidas = ConcurrentHashMap.newKeySet<String>()
    private val limiteCapas = Semaphore(4)
    private val baixando = ConcurrentHashMap<String, Int>()
    private val trabalhos = ConcurrentHashMap<String, Deferred<ResultadoInstalacao>>()
    private val aConfirmar = ConcurrentHashMap<String, Pendente>()
    private val ultimoEnvio = ConcurrentHashMap<String, Long>()
    private val filaDownload = Semaphore(2)

    private class Pendente(val repo: String, val pacote: String, val tag: String, val idPedido: String)

    init {
        escopo.launch { capasSgdb.chaveInvalida.collect { if (it) _avisos.emit("O SteamGridDB recusou a chave.") } }
        // instalou ou removeu por fora: a lista acompanha
        val filtro = IntentFilter().apply { addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package") }
        val ouvinte = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { pacotes.mudou(); escopo.launch { republicar() } } }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(ouvinte, filtro, Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(ouvinte, filtro)
    }

    companion object {
        @Volatile private var instancia: Repositorio? = null
        fun obter(contexto: Context): Repositorio = instancia ?: synchronized(this) { instancia ?: Repositorio(contexto).also { instancia = it } }
        /** Limite da galeria (#3). */
        private const val GALERIA_MAXIMA = 10
        private const val DOIS_DIAS = 2 * Validade.VINTE_QUATRO_HORAS
    }

    var chaveSteamGridDb: String
        get() = capasSgdb.chave
        set(valor) { capasSgdb.chave = valor; capasPedidas.clear() }

    /* ------------------------------------------------------------ catálogo */

    /** Busca o catálogo. Com `forcar` falso, o cache de até 6 h é usado. */
    suspend fun atualizar(forcar: Boolean = false) = withContext(Dispatchers.IO) {
        atualizacao.withLock {
            if (_estado.value is EstadoCatalogo.Erro) _estado.value = EstadoCatalogo.Carregando
            try {
                val r = online.carregar(forcar)
                val d = android.carregar(forcar)
                val lista = r.ports.filterNot { Vr.ehVr(it.titulo) || Emulador.eh(it.descricao) }.map { enriquecer(it, d.ports[it.id]) } + d.apps.flatMap(::jogosDoApp)
                val ordem = java.text.Collator.getInstance(java.util.Locale("pt", "BR"))
                pacotes.mudou()
                synchronized(lock) { base = lista.sortedWith(compareBy(ordem) { it.titulo }); dados = d; atualizadoEm = r.atualizadoEm; doCache = r.doCache }
                republicar()
                escopo.launch { conferirInstalados(); if (ajustes.sozinho && semCusto()) atualizarTodos() }
            } catch (_: IOException) {
                if (_estado.value !is EstadoCatalogo.Pronto) _estado.value = EstadoCatalogo.Erro("Sem conexão")
            } catch (_: JSONException) {
                if (_estado.value !is EstadoCatalogo.Pronto) _estado.value = EstadoCatalogo.Erro("A lista não carregou")
            }
        }
    }

    private fun enriquecer(p: Port, i: InfoAndroid?): Port = if (i == null) p else p.copy(
        pacote = i.pacote, requisitos = i.requisitos, capturas = (i.gameplay + i.capturas).take(GALERIA_MAXIMA), capaUrl = i.capa ?: p.capaUrl, ano = i.ano, mesmoNome = i.mesmoNome,
        atualizadoEm = i.release?.publicadoEm ?: p.atualizadoEm,
    )

    /** Cada jogo da lista do app vira uma recomp, que se junta às outras do mesmo jogo pelo título. */
    private fun jogosDoApp(a: AppVarios): List<Port> = a.jogos.map { j ->
        val id = "${a.id}:${j.id}"
        Port(
            id = id, titulo = j.nome, logo = Titulo.logo(j.nome), nomePort = a.nome, tipo = "", plataforma = Plataformas.nome(a.plataforma),
            repo = a.repo.orEmpty(), descricao = "", arquivoQueServe = "", tamanho = "", versaoMaisNova = null, pacote = a.info.pacote,
            cores = Paleta.de(id), atualizadoEm = a.info.release?.publicadoEm, requisitos = a.info.requisitos,
            avaliacao = Vereditos.avaliacao(j.avaliacao, if (j.avaliacao == null) "github-app" else "curated"),
            capaUrl = j.capa, ano = j.ano, mesmoNome = j.mesmoNome, appMulti = AppMulti(a.id, a.nome, a.pagina, j.id, a.classe, a.extra),
        )
    }

    /** Se a cópia do robô está velha, os instalados perguntam a versão direto ao GitHub. */
    private suspend fun conferirInstalados() {
        val doRobo = dados.atualizadoEm?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
        if (Validade.fresco(doRobo, System.currentTimeMillis(), DOIS_DIAS)) return
        val lista = synchronized(lock) { base.toList() }.distinctBy { it.unidade }.filter { instaladoDe(it) != null && it.repo.isNotEmpty() }
        for (p in lista) releases.ultima(p.repo, p.canal, p.padraoApk)?.let { synchronized(lock) { releasesNovas[p.unidade] = juntar(it, releaseDoRobo(p)) } }
        if (lista.isNotEmpty()) republicar()
    }

    private val Port.unidade: String get() = appMulti?.id ?: id

    private fun releaseDoRobo(p: Port): Release? = p.appMulti?.let { m -> dados.apps.find { it.id == m.id }?.info?.release } ?: dados.ports[p.id]?.release
    private fun releaseDe(p: Port): Release? = releasesNovas[p.unidade] ?: releaseDoRobo(p)

    /** A resposta do GitHub não traz o número do APK; se for a mesma tag, aproveita o que o robô leu. */
    private fun juntar(nova: Release, robo: Release?) = if (robo?.tag == nova.tag) nova.copy(versao = robo.versao, codigo = robo.codigo) else nova

    private fun port(id: String): Port? = synchronized(lock) { base.find { it.id == id } }

    /* ------------------------------------------------------------ instalar */

    fun podeInstalar() = instalador.podeInstalar()
    fun livre(): Long = instalador.livre()

    /** Baixa o APK da última versão e entrega ao instalador do sistema. Sobrevive à troca de tela. */
    suspend fun instalar(id: String): ResultadoInstalacao {
        val p = port(id) ?: return ResultadoInstalacao.Falhou("Essa recomp saiu da lista.")
        val u = p.unidade
        val t = synchronized(trabalhos) {
            trabalhos[u]?.let { return@synchronized it }
            escopo.async { instalarAgora(p) }.also { t -> trabalhos[u] = t; t.invokeOnCompletion { trabalhos.remove(u, t) } }
        }
        return try { t.await() } catch (e: CancellationException) { if (t.isCancelled) ResultadoInstalacao.Cancelado else throw e }
    }

    fun cancelar(id: String) {
        val u = port(id)?.unidade ?: return
        trabalhos[u]?.cancel()
        tirarProgresso(u)
    }

    suspend fun atualizarTodos() {
        val pronto = _estado.value as? EstadoCatalogo.Pronto ?: return
        if (!instalador.podeInstalar()) return
        pronto.ports.filter { it.estado == Estado.ATUALIZAR }.distinctBy { it.port.unidade }.map { p ->
            escopo.async { instalar(p.port.id).let { r -> if (r is ResultadoInstalacao.Falhou) _avisos.emit("${Titulo.semParenteses(p.port.titulo)}: ${r.mensagem}") } }
        }.forEach { it.await() }
    }

    private suspend fun instalarAgora(p: Port): ResultadoInstalacao {
        if (!instalador.podeInstalar()) return ResultadoInstalacao.PrecisaPermissao(instalador.intentPermissao())
        if (p.repo.isEmpty()) return ResultadoInstalacao.Falhou("Esse app só é baixado na página do projeto.")
        val u = p.unidade
        marcarProgresso(u, 0)
        return try {
            filaDownload.withPermit {
                val doRobo = releaseDoRobo(p)
                // os apps de vários jogos não têm padrão de nome no catálogo: vale a release do robô
                val r = (if (p.appMulti == null) releases.ultima(p.repo, p.canal, p.padraoApk)?.let { juntar(it, doRobo) } else null) ?: doRobo
                    ?: return@withPermit falha(u, "O projeto não tem um APK para baixar agora.")
                // o APK baixado e o app instalado ocupam espaço ao mesmo tempo
                if (r.tamanhoBytes * 5 / 2 > instalador.livre()) return@withPermit falha(u, "Falta espaço: precisa de ${Tamanhos.formatar(r.tamanhoBytes * 5 / 2)} livres.")
                val contexto = kotlin.coroutines.coroutineContext
                val apk = instalador.baixar(u.replace(Regex("[^A-Za-z0-9._-]"), "_"), r.apkUrl) { contexto.ensureActive(); marcarProgresso(u, it.coerceAtMost(99)) }
                contexto.ensureActive()
                val pacote = instalador.lerPacote(apk) ?: return@withPermit falha(u, "O arquivo baixado não é um app válido.")
                aConfirmar[u] = Pendente(p.repo, pacote.nome, r.tag, p.id)
                marcarProgresso(u, 100)
                instalador.enviar(apk, pacote.nome, u)
                apk.delete()
                ResultadoInstalacao.Iniciado
            }
        } catch (e: CancellationException) {
            tirarProgresso(u); throw e
        } catch (_: IOException) {
            falha(u, "O download parou. Confira a conexão.")
        } catch (_: Exception) {
            falha(u, "A instalação não foi concluída.")
        }
    }

    private fun falha(u: String, texto: String): ResultadoInstalacao { tirarProgresso(u); return ResultadoInstalacao.Falhou(texto) }

    /** Chamado pelo ReceptorInstalacao quando o sistema responde. Erro vazio: o próprio jogador cancelou, não há o que avisar. */
    internal fun aoTerminarInstalacao(unidade: String, erro: String?) {
        escopo.launch {
            val p = aConfirmar.remove(unidade)
            if (erro == null && p != null) {
                pacotes.gravar(p.repo, p.pacote, unidade, p.tag)
                // num app de vários jogos, o jogo que levou à instalação entra na biblioteca
                if (port(p.idPedido)?.appMulti != null) meus.edit().putBoolean(p.idPedido, true).apply()
                if (uso.getLong(p.idPedido, 0L) == 0L) uso.edit().putLong("instalado:${p.idPedido}", System.currentTimeMillis()).apply()
            }
            pacotes.mudou()
            tirarProgresso(unidade)
            if (!erro.isNullOrEmpty()) _avisos.emit(erro)
        }
    }

    /* ------------------------------------------------------------ desinstalar (#10) */

    /** Remove a recomp. Num app de vários jogos, só tira o jogo da biblioteca: o app serve a outros. */
    fun remover(id: String) {
        val p = port(id) ?: return
        if (p.appMulti != null) { meus.edit().remove(id).apply(); escopo.launch { republicar() } } else pacoteDe(p)?.let(instalador::desinstalar)
    }

    fun removerApp(appId: String) { dados.apps.find { it.id == appId }?.info?.pacote?.let(instalador::desinstalar) }

    internal fun aoTerminarRemocao(pacote: String, ok: Boolean) { if (ok) pacotes.esquecer(pacote); pacotes.mudou(); escopo.launch { republicar() } }

    /* ------------------------------------------------------------ abrir, nota, uso */

    /** Abre a recomp (num app de vários jogos, já no jogo) e marca o uso. Falso se não dá pra abrir. */
    fun abrir(id: String): Boolean {
        val p = port(id) ?: return false
        val pacote = pacoteDe(p) ?: return false
        val m = p.appMulti
        val direto = if (m?.classe != null && m.extra != null) Intent(Intent.ACTION_MAIN).setClassName(pacote, m.classe!!).putExtra(m.extra, m.jogoId) else null
        val ok = listOfNotNull(direto, app.packageManager.getLaunchIntentForPackage(pacote)).any { i ->
            try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
        }
        if (ok) {
            uso.edit().putLong(id, System.currentTimeMillis()).apply()
            if (m != null) meus.edit().putBoolean(id, true).apply()
        }
        return ok
    }

    fun usoDe(id: String): Long = maxOf(uso.getLong(id, 0L), uso.getLong("instalado:$id", 0L))

    fun notaDe(id: String): Nota? = notas.getString(id, null)?.let { n -> Nota.entries.find { it.name == n } }
    fun anotar(id: String, nota: Nota?) { notas.edit().apply { if (nota == null) remove(id) else putString(id, nota.name) }.apply(); escopo.launch { republicar() } }

    fun pagina(id: String): String? = port(id)?.let { p -> if (p.repo.isNotEmpty()) "https://github.com/${p.repo}" else p.appMulti?.pagina }

    /* ------------------------------------------------------------ imagens */

    /** Pede a capa uma vez por recomp. Só o que o robô não achou: SteamGridDB, se houver chave. */
    fun pedirCapa(id: String) {
        val p = port(id) ?: return
        if (p.capaUrl != null || synchronized(lock) { capas.containsKey(id) } || !capasPedidas.add(id)) return
        escopo.launch {
            limiteCapas.withPermit {
                val url = capasSgdb.buscar(p.titulo, p.ano, p.mesmoNome.isNotEmpty()).first ?: return@withPermit
                synchronized(lock) { capas[id] = url }
                republicarLogo()
            }
        }
    }


    /* ------------------------------------------------------------ interno */

    private fun marcarProgresso(u: String, pct: Int) {
        val agora = System.currentTimeMillis()
        if (pct in 1..98 && agora - (ultimoEnvio[u] ?: 0L) < 250) return
        ultimoEnvio[u] = agora
        baixando[u] = pct
        republicar()
    }

    private fun tirarProgresso(u: String) { baixando.remove(u); ultimoEnvio.remove(u); republicar() }

    private fun pacoteDe(p: Port): String? = p.repo.takeIf { it.isNotEmpty() }?.let(pacotes::pacoteDe) ?: p.pacote

    /** Dois ports com o mesmo pacote: só o dono está instalado. Instalado por fora, fica com o mais conhecido. */
    private fun instaladoDe(p: Port): Pacotes.Instalado? {
        val pacote = pacoteDe(p) ?: return null
        val i = pacotes.instalado(pacote) ?: return null
        val dono = pacotes.donoDe(pacote) ?: base.filter { it.pacote == pacote }.maxByOrNull { it.estrelas ?: -1 }?.unidade
        return i.takeIf { dono == null || dono == p.unidade }
    }

    @Volatile private var republicarMarcado = false

    /** As capas chegam aos montes ao rolar a lista: junta num só redesenho. */
    private fun republicarLogo() {
        if (republicarMarcado) return
        republicarMarcado = true
        escopo.launch { kotlinx.coroutines.delay(200); republicarMarcado = false; republicar() }
    }

    /** Recalcula a lista inteira e publica. Chamado com qualquer mudança de dado. */
    private fun republicar() {
        synchronized(lock) {
            if (base.isEmpty()) return
            val agora = System.currentTimeMillis()
            val instalados = HashMap<String, Pacotes.Instalado?>()
            val lista = base.map { p -> montar(p, instalados.getOrPut(p.unidade) { instaladoDe(p) }, agora) }
            val apps = dados.apps.map { a ->
                val i = instalados[a.id]
                val r = releasesNovas[a.id] ?: a.info.release
                AppNaTela(
                    a.id, a.nome, Plataformas.nome(a.plataforma), a.repo?.let { "https://github.com/$it" } ?: a.pagina, instalavel = a.repo != null && r != null,
                    instalado = i != null, atualizar = i != null && temAtualizacao(a.info.pacote, i, r), progresso = baixando[a.id],
                    tamanho = Tamanhos.formatar(i?.bytes ?: r?.tamanhoBytes ?: 0L), jogos = lista.filter { it.port.appMulti?.id == a.id },
                )
            }
            _estado.value = EstadoCatalogo.Pronto(lista, apps, atualizadoEm, doCache)
        }
    }

    private fun temAtualizacao(pacote: String?, i: Pacotes.Instalado, r: Release?): Boolean =
        r != null && Atualizacao.existe(i.codigo, r.codigo, pacote?.let(pacotes::tagDe), r.tag)

    /** Estado e veredito de uma recomp a partir dos fatos. Chamado com o lock. */
    private fun montar(p0: Port, i: Pacotes.Instalado?, agora: Long): PortNaTela {
        val r = releaseDe(p0)
        val pacote = pacoteDe(p0)
        // ter o app de vários jogos não é ter os 153 jogos: só os que o jogador escolheu
        val meu = i != null && (p0.appMulti == null || meus.getBoolean(p0.id, false))
        val atualizar = i != null && temAtualizacao(pacote, i, r)
        val p = p0.copy(
            pacote = pacote, versaoMaisNova = r?.let { it.versao ?: Versoes.semV(it.tag) },
            tamanho = Tamanhos.formatar(i?.bytes ?: r?.tamanhoBytes ?: 0L),
            capaUrl = p0.capaUrl ?: capas[p0.id], atualizadoEm = r?.publicadoEm ?: p0.atualizadoEm,
        )
        val v = Vereditos.calcular(p.avaliacao, p.atualizadoEm, p.requisitos, aparelho, notaDe(p.id), agora)
        val progresso = baixando[p.unidade]
        val estado = when {
            progresso != null -> Estado.BAIXANDO
            // a versão só entra na conta quando há mesmo atualização
            else -> Prontidao.calcular(Fatos(meu, i?.versao, if (atualizar) "nova" else i?.versao, Arquivo.CONFERIDO, v.nivel != Nivel.NAO_RODA || meu))
        }
        return PortNaTela(p, estado, if (meu) i?.versao else null, progresso, v)
    }

    /** Wi-Fi ou outra rede sem limite de dados. */
    private fun semCusto(): Boolean = (app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).let { it.activeNetwork != null && !it.isActiveNetworkMetered }

    /** Intent da página no navegador. */
    fun intentPagina(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))
}
