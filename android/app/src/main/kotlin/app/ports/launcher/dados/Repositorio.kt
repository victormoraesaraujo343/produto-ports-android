package app.ports.launcher.dados

import kotlinx.coroutines.CompletableDeferred
import app.ports.core.PastaDoJogo
import android.net.Uri
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.Build
import app.ports.core.Aparelho
import app.ports.core.AppMulti
import app.ports.core.Arquivo
import app.ports.core.Artes
import app.ports.core.Atualizacao
import app.ports.core.Casamento
import app.ports.core.Emulador
import app.ports.core.Estado
import app.ports.core.Fatos
import app.ports.core.Galeria
import app.ports.core.Nota
import app.ports.core.OrdemDaCapa
import app.ports.core.Plataformas
import app.ports.core.Port
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.ports.core.PortNaTela
import app.ports.core.Prontidao
import app.ports.core.Tamanhos
import app.ports.core.Titulo
import app.ports.core.Validade
import app.ports.core.Selos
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
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * A porta de entrada da tela: catálogo, selo e estado de cada recomp,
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
    val pastas = Pastas(app)

    private val cofre = Cofre(app).apply { trazerDe(app.getSharedPreferences("ajustes", Context.MODE_PRIVATE), listOf(Cofre.STEAMGRID, Cofre.IGDB_ID, Cofre.IGDB_SEGREDO)) }
    private val capasSgdb = Capas(app, cofre)
    private val igdb = Igdb(app, cofre)
    /** Capas que o jogador escolheu, por recomp (id -> url). */
    private val escolhidas = app.getSharedPreferences("capas-escolhidas", Context.MODE_PRIVATE)
    private val uso = app.getSharedPreferences("uso", Context.MODE_PRIVATE)
    private val notas = app.getSharedPreferences("notas", Context.MODE_PRIVATE)
    private val meus = app.getSharedPreferences("meus", Context.MODE_PRIVATE)

    /* ------------------------------------------------------------ pastas dos jogos (D-034) */

    private val prefsDasPastas = app.getSharedPreferences("pastas", Context.MODE_PRIVATE)
    /** A pasta onde o app organiza os jogos (ex.: `Ports`), liberada uma vez pelo jogador. */
    var raiz by androidx.compose.runtime.mutableStateOf(prefsDasPastas.getString(RAIZ, null))
        private set
    /** A pasta de cada recomp que não tem pasta fixa: a criada dentro da Ports, ou a que o jogador apontou. */
    val associadas = androidx.compose.runtime.mutableStateMapOf<String, String>().apply { prefsDasPastas.all.forEach { (k, v) -> if (k != RAIZ && v is String) put(k, v) } }

    fun usarRaiz(caminho: String) { raiz = caminho; prefsDasPastas.edit().putString(RAIZ, caminho).apply() }
    fun associar(id: String, caminho: String) { associadas[id] = caminho; prefsDasPastas.edit().putString(id, caminho).apply() }
    private fun desassociar(caminho: String) { associadas.filterValues { it.equals(caminho, ignoreCase = true) }.keys.toList().forEach { associadas.remove(it); prefsDasPastas.edit().remove(it).apply() } }

    /** A pasta dos arquivos da recomp: a que o projeto declara ou a associada. */
    fun pastaDe(p: Port): PastaDoJogo? = p.pasta ?: associadas[p.id]?.let { PastaDoJogo.de(it, null) }

    /** Cria a pasta da recomp dentro da Ports, se ela não tem pasta fixa nem associada. */
    suspend fun criarPastaDoJogo(p: Port) {
        if (p.pasta != null || p.appMulti != null || associadas[p.id] != null) return
        val r = raiz?.let { PastaDoJogo.de(it, null) } ?: return
        val acima = pastas.acesso(r) ?: return
        pastas.criar(acima, nomeDaPasta(Titulo.semParenteses(p.titulo)))?.let { associar(p.id, it) }
    }
    val ajustes = Ajustes(app)

    /** Carregador de imagens (a UI usa `imagens.carregar(url, largura)`). */
    val imagens = Imagens(app)

    val aparelho: Aparelho = run {
        val mem = ActivityManager.MemoryInfo()
        (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
        Aparelho(Build.MODEL, Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS.toList(), Selos.ramNominal(mem.totalMem))
    }

    private val _estado = MutableStateFlow<EstadoCatalogo>(EstadoCatalogo.Carregando)
    val estado: StateFlow<EstadoCatalogo> = _estado.asStateFlow()

    /** Só o que a tela não mostra sozinha: falhas. */
    private val _avisos = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val avisos: SharedFlow<String> = _avisos.asSharedFlow()
    private val _instalados = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    private val _conectados = MutableSharedFlow<String>(extraBufferCapacity = 2)
    /** Deu certo, e vale dizer (fonte de capas conectada, arquivos apagados). */
    val conectados: SharedFlow<String> = _conectados.asSharedFlow()
    /** Uma instalação acabou bem. */
    val instalados: SharedFlow<Unit> = _instalados.asSharedFlow()

    private val atualizacao = Mutex()
    private val lock = Any()
    private var base: List<Port> = emptyList()
    private var dados = CatalogoAndroid.Dados(emptyMap(), emptyList(), null)
    private var atualizadoEm: String? = null
    private val releasesNovas = HashMap<String, Release>() // por unidade, vindas do GitHub
    private val capasAuto = HashMap<String, String>() // capa do SteamGridDB achada pela busca automática
    private val igdbDe = HashMap<String, JogoIgdb>()  // jogo do IGDB por recomp: capa, artes e telas
    private val provisorias = HashSet<String>()        // recomps cuja capa do robô é de outro console
    private val artesDe = HashMap<String, Artes>()     // arte larga e logo do SteamGridDB, por recomp
    private val artesPedidas = ConcurrentHashMap.newKeySet<String>()
    private val capasPedidas = ConcurrentHashMap.newKeySet<String>()
    private val limiteCapas = Semaphore(4)
    private val baixando = ConcurrentHashMap<String, Int>()
    private val trabalhos = ConcurrentHashMap<String, Deferred<ResultadoInstalacao>>()
    private val sessoes = ConcurrentHashMap<String, Int>()

    /** Perguntas do Android (instalar, atualizar, desinstalar) que chegaram com o launcher fora da tela. */
    private val perguntas = ConcurrentLinkedQueue<Pair<String, Intent>>()
    @Volatile private var naTela = false
    private val ultimoEnvio = ConcurrentHashMap<String, Long>()
    private val filaDownload = Semaphore(2)

    init {
        escopo.launch { capasSgdb.chaveInvalida.collect { if (it) _avisos.emit("O SteamGridDB recusou a chave.") } }
        escopo.launch { igdb.chaveInvalida.collect { if (it) _avisos.emit("O IGDB recusou a chave.") } }
        // instalou ou removeu por fora: a lista acompanha
        val filtro = IntentFilter().apply { addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package") }
        val ouvinte = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) {
            val pacote = i.data?.schemeSpecificPart
            // removido por fora: o próximo app com esse nome de pacote pode ser de outro projeto
            if (pacote != null && i.action == Intent.ACTION_PACKAGE_REMOVED && !i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) pacotes.esquecer(pacote)
            pacotes.mudou()
            escopo.launch { republicar() }
        } }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(ouvinte, filtro, Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(ouvinte, filtro)
    }

    companion object {
        @Volatile private var instancia: Repositorio? = null
        fun obter(contexto: Context): Repositorio = instancia ?: synchronized(this) { instancia ?: Repositorio(contexto).also { instancia = it } }
        private const val DOZE_HORAS = 12L * 60 * 60 * 1000
        private const val DOIS_DIAS = 2 * Validade.VINTE_QUATRO_HORAS
        private const val MAXIMO_BUSCA = 12
    }

    var chaveSteamGridDb: String
        get() = capasSgdb.chave
        set(valor) { capasSgdb.chave = valor; capasPedidas.clear(); artesPedidas.clear(); if (valor.isEmpty()) synchronized(lock) { artesDe.clear() }; republicar() }

    /** Confere a chave com o site antes de guardar. A resposta chega por `avisos`. */
    fun conectarSteamGrid(texto: String) {
        escopo.launch {
            val chave = Artes.chaveEm(texto)
            val vale = if (chave == null) null else try { capasSgdb.vale(chave) } catch (_: IOException) { _avisos.emit("O SteamGridDB não respondeu."); return@launch }
            if (chave != null && vale == true) { withContext(Dispatchers.Main) { chaveSteamGridDb = chave }; _conectados.emit("SteamGridDB conectado") } else _avisos.emit(if (chave == null) "Isso não parece uma chave do SteamGridDB." else "O SteamGridDB recusou a chave.")
        }
    }

    /* ------------------------------------------------------------ catálogo */

    /**
     * Mostra na hora o que já está no aparelho e depois busca o que houver de novo (o cache vale 6 h).
     * `forcar`: o jogador pediu, então a falta de rede vira aviso.
     */
    suspend fun atualizar(forcar: Boolean = false) = withContext(Dispatchers.IO) {
        atualizacao.withLock {
            val primeira = synchronized(lock) { base.isEmpty() }
            if (primeira) online.local()?.let { publicar(it, android.local()) }
            var semRede = false
            val nova = try { online.buscar(forcar) } catch (_: IOException) { semRede = true; null }
            if (!semRede) android.buscar(forcar)
            val r = nova ?: if (primeira && semRede) null else online.local()
            if (r != null) publicar(r, android.local())
            if (semRede && forcar) _avisos.emit("Sem conexão")
            if (synchronized(lock) { base.isEmpty() }) { _estado.value = EstadoCatalogo.Erro("Sem conexão"); return@withLock }
            escopo.launch { conferirInstalados(); if (primeira && ajustes.sozinho && semCusto()) atualizarTodos(sozinho = true) }
        }
    }

    private fun publicar(r: CatalogoOnline.Resultado, d: CatalogoAndroid.Dados) {
        val lista = r.ports.filterNot { Vr.ehVr(it.titulo) || Emulador.eh(it.descricao) }.map { enriquecer(it, d.ports[it.id]) } + d.apps.flatMap(::jogosDoApp)
        val ordem = java.text.Collator.getInstance(java.util.Locale("pt", "BR"))
        val ordenada = lista.sortedWith(compareBy(ordem) { it.titulo })
        val provisoriasNovas = r.ports.filter { d.ports[it.id]?.capaProvisoria == true }.map { it.id } +
            d.apps.flatMap { a -> a.jogos.filter { it.capaProvisoria }.map { "${a.id}:${it.id}" } }
        synchronized(lock) { base = ordenada; dados = d; atualizadoEm = r.atualizadoEm; provisorias.clear(); provisorias.addAll(provisoriasNovas) }
        republicar()
    }

    private fun enriquecer(p: Port, i: InfoAndroid?): Port = if (i == null) p else p.copy(
        titulo = i.titulo ?: p.titulo, plataforma = i.plataforma?.let(Plataformas::nome) ?: p.plataforma,
        pacote = i.pacote, requisitos = i.requisitos, capturas = (i.gameplay + i.capturas).distinct(), capaUrl = i.capa ?: p.capaUrl, pasta = i.pasta, ano = i.ano, mesmoNome = i.mesmoNome,
        atualizadoEm = i.release?.publicadoEm ?: p.atualizadoEm,
    )

    /** Cada jogo da lista do app vira uma recomp, que se junta às outras do mesmo jogo pelo título. */
    private fun jogosDoApp(a: AppVarios): List<Port> = a.jogos.map { j ->
        val id = "${a.id}:${j.id}"
        Port(
            id = id, titulo = j.nome, nomePort = a.nome, plataforma = Plataformas.nome(a.plataforma),
            repo = a.repo.orEmpty(), descricao = "", tamanho = "", versaoMaisNova = null, pacote = a.info.pacote,
            atualizadoEm = a.info.release?.publicadoEm, requisitos = a.info.requisitos,
            avaliacao = Selos.avaliacao(j.avaliacao, if (j.avaliacao == null) "github-app" else "curated"),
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
    private fun releaseDe(p: Port): Release? = maisNova(releasesNovas[p.unidade], releaseDoRobo(p))
    private fun maisNova(a: Release?, b: Release?) = if (a == null || b != null && Atualizacao.maisNova(b.publicadoEm, a.publicadoEm)) b else a

    /** A resposta do GitHub não traz o número do APK; se for a mesma tag, aproveita o que o robô leu. */
    private fun juntar(nova: Release, robo: Release?) = if (robo?.tag == nova.tag) nova.copy(versao = robo.versao, codigo = robo.codigo) else nova

    private fun port(id: String): Port? = synchronized(lock) { base.find { it.id == id } }

    /* ------------------------------------------------------------ instalar */

    fun podeInstalar() = instalador.podeInstalar()
    fun livre(): Long = instalador.livre()

    /**
     * Baixa o APK da última versão e entrega ao instalador do sistema. Sobrevive à troca de tela.
     * `escolhido`: pedido a partir de um jogo; num app de vários jogos, é ele que entra na biblioteca.
     */
    suspend fun instalar(id: String, escolhido: Boolean = true): ResultadoInstalacao {
        val p = port(id) ?: return ResultadoInstalacao.Falhou("Essa recomp saiu da lista.")
        val u = p.unidade
        val t = synchronized(trabalhos) {
            trabalhos[u] ?: escopo.async { instalarAgora(p, escolhido) }.also { t ->
                trabalhos[u] = t
                ServicoDownload.ligar(app)
                t.invokeOnCompletion { trabalhos.remove(u, t); escopo.launch { kotlinx.coroutines.delay(2000); if (trabalhos.isEmpty()) ServicoDownload.desligar(app) } }
            }
        }
        return try { t.await() } catch (e: CancellationException) { if (t.isCancelled) ResultadoInstalacao.Cancelado else throw e }
    }

    /** Vale na hora, mesmo com a rede parada: o trabalho antigo sai da lista e morre sozinho. */
    fun cancelar(id: String) {
        val u = port(id)?.unidade ?: return
        synchronized(trabalhos) { trabalhos.remove(u) }?.cancel()
        perguntas.removeAll { it.first == u }
        sessoes.remove(u)?.let(instalador::abandonar)
        escopo.launch { tirarProgresso(u) }
    }

    /** Sobras de uma vez em que o app foi fechado no meio. Chamado ao abrir. */
    fun limparSobras() { if (trabalhos.isEmpty()) escopo.launch { instalador.limpar() } }

    /** `sozinho`: sem o jogador pedir. Atualizar fecha o app, então quem foi jogado há pouco fica pra depois. */
    suspend fun atualizarTodos(sozinho: Boolean = false) {
        val pronto = _estado.value as? EstadoCatalogo.Pronto ?: return
        if (!instalador.podeInstalar()) return
        val limite = System.currentTimeMillis() - DOZE_HORAS
        val ports = pronto.ports.filter { it.port.appMulti == null && it.estado == Estado.ATUALIZAR }.filter { !sozinho || uso.getLong(it.port.id, 0L) < limite }
        val apps = pronto.apps.filter { a -> a.atualizar && a.progresso == null && (!sozinho || a.jogos.all { uso.getLong(it.port.id, 0L) < limite }) }
        (ports.map { it.port.id to Titulo.semParenteses(it.port.titulo) } + apps.mapNotNull { a -> a.jogos.firstOrNull()?.let { it.port.id to a.nome } }).map { (id, nome) ->
            escopo.async { instalar(id, escolhido = false).let { r -> if (r is ResultadoInstalacao.Falhou) _avisos.emit("$nome: ${r.mensagem}") } }
        }.forEach { it.await() }
    }

    private suspend fun instalarAgora(p: Port, escolhido: Boolean): ResultadoInstalacao {
        if (p.repo.isEmpty()) return ResultadoInstalacao.Falhou("Esse app só é baixado na página do projeto.")
        val u = p.unidade
        marcarProgresso(u, 0)
        var apk: java.io.File? = null
        return try {
            filaDownload.withPermit {
                val contexto = kotlin.coroutines.coroutineContext
                val conferir = { contexto.ensureActive() }
                val doRobo = releaseDoRobo(p)
                // os apps de vários jogos não têm padrão de nome no catálogo: vale a release do robô
                val doGitHub = if (p.appMulti == null) releases.ultima(p.repo, p.canal, p.padraoApk, forcar = true)?.let { juntar(it, doRobo) } else null
                val r = (if (doGitHub != null && doRobo != null && Atualizacao.maisNova(doRobo.publicadoEm, doGitHub.publicadoEm)) doRobo else doGitHub ?: doRobo)
                    ?: return@withPermit falha(u, "O projeto não tem um APK para baixar agora.")
                // o APK baixado e o app instalado ocupam espaço ao mesmo tempo
                if (r.tamanhoBytes * 5 / 2 > instalador.livre()) return@withPermit falha(u, "Falta espaço: precisa de ${Tamanhos.formatar(r.tamanhoBytes * 5 / 2).replace('.', ',')} livres.")
                conferir()
                val arquivo = instalador.baixar(r.apkUrl, { conferir(); marcarProgresso(u, it.coerceAtMost(99)) }, conferir).also { apk = it }
                val pacote = instalador.lerPacote(arquivo) ?: return@withPermit falha(u, "O arquivo baixado não é um app válido.")
                marcarProgresso(u, 100)
                instalador.enviar(arquivo, Pedido(u, p.repo, pacote, r.tag, r.publicadoEm, p.id, escolhido), conferir) { sessoes[u] = it }
                synchronized(lock) { releasesNovas[u] = r }
                ResultadoInstalacao.Iniciado
            }
        } catch (e: CancellationException) {
            throw e // quem cancelou já tirou o progresso
        } catch (_: IOException) {
            falha(u, "O download parou. Confira a conexão.")
        } catch (_: Exception) {
            falha(u, "A instalação não foi concluída.")
        } finally {
            apk?.delete()
        }
    }

    private fun falha(u: String, texto: String): ResultadoInstalacao { tirarProgresso(u); return ResultadoInstalacao.Falhou(texto) }

    /** A pergunta do Android só aparece com o launcher na tela; fora dela, espera a volta. */
    internal fun confirmar(unidade: String, pergunta: Intent) { perguntas.add(unidade to pergunta); if (naTela) perguntar() }

    fun entrouNaTela() { naTela = true; perguntar() }
    fun saiuDaTela() { naTela = false }

    private fun perguntar() {
        val (_, pergunta) = perguntas.poll() ?: return
        try { app.startActivity(pergunta.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) { }
    }

    /** Chamado pelo ReceptorInstalacao quando o sistema responde. Erro vazio: o próprio jogador cancelou, não há o que avisar. */
    internal fun aoTerminarInstalacao(p: Pedido, sessao: Int, erro: String?) {
        escopo.launch {
            if (erro == null) {
                pacotes.gravar(p)
                // num app de vários jogos, o jogo que levou à instalação entra na biblioteca
                if (p.escolhido) {
                    if (port(p.idPedido)?.appMulti != null || ':' in p.idPedido) meus.edit().putBoolean(p.idPedido, true).apply()
                    if (uso.getLong(p.idPedido, 0L) == 0L) uso.edit().putLong("instalado:${p.idPedido}", System.currentTimeMillis()).apply()
                    // com a pasta Ports liberada, cada jogo instalado ganha a sua lá dentro
                    port(p.idPedido)?.let { criarPastaDoJogo(it) }
                }
            }
            pacotes.mudou()
            // resposta de uma tentativa antiga não mexe na que está em andamento
            if (sessoes[p.unidade] == null || sessoes[p.unidade] == sessao) { sessoes.remove(p.unidade); if (trabalhos[p.unidade] == null || erro == null) tirarProgresso(p.unidade) }
            if (erro == null) _instalados.emit(Unit) else if (erro.isNotEmpty()) _avisos.emit(erro)
        }
    }

    /* ------------------------------------------------------------ desinstalar (#10) */

    /** Num app de vários jogos, só tira o jogo da biblioteca: o app serve a outros. */
    fun tirarDaBiblioteca(id: String) { meus.edit().remove(id).apply(); escopo.launch { republicar() } }

    /** Bytes do APK instalado. O que o app guardou no espaço dele sai junto, mas só o Android sabe quanto é. */
    fun bytesDe(id: String): Long = port(id)?.let(::instaladoDe)?.bytes ?: 0L
    fun bytesDoApp(appId: String): Long = dados.apps.find { it.id == appId }?.info?.pacote?.let(pacotes::instalado)?.bytes ?: 0L

    private val remocoes = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    /**
     * Desinstala um por vez (o Android pergunta em cada um) e só então apaga as pastas. Se o jogador
     * disser não em algum, as pastas ficam: ele mudou de ideia.
     */
    fun desinstalar(ids: List<String>, arquivos: List<Pair<Uri, PastaDoJogo>>) = escopo.launch {
        for (pacote in ids.mapNotNull { port(it)?.let(::pacoteDe) }.distinct()) if (!remover(pacote)) return@launch
        var livres = 0L
        for ((arvore, p) in arquivos) { val n = pastas.tamanho(arvore) ?: 0L; if (pastas.apagar(arvore, p)) { livres += n; desassociar(p.caminho) } else _avisos.emit("A pasta ${p.caminho} não foi apagada inteira.") }
        if (livres > 0) _conectados.emit("${Tamanhos.formatar(livres).replace('.', ',')} de arquivos apagados")
    }
    fun desinstalarApp(appId: String) { escopo.launch { dados.apps.find { it.id == appId }?.info?.pacote?.let { remover(it) } } }

    private suspend fun remover(pacote: String): Boolean {
        val resposta = CompletableDeferred<Boolean>().also { remocoes.put(pacote, it)?.cancel() }
        instalador.desinstalar(pacote)
        return try { resposta.await() } catch (e: CancellationException) { if (resposta.isCancelled) false else throw e }
    }

    internal fun aoTerminarRemocao(pacote: String, ok: Boolean) { if (ok) pacotes.esquecer(pacote); pacotes.mudou(); remocoes.remove(pacote)?.complete(ok); escopo.launch { republicar() } }

    /* ------------------------------------------------------------ abrir, nota, uso */

    /** Abre a recomp (num app de vários jogos, já no jogo) e marca o uso. Falso se não dá pra abrir. */
    fun abrir(id: String, iniciar: (Intent) -> Unit): Boolean {
        val p = port(id) ?: return false
        val pacote = pacoteDe(p) ?: return false
        val m = p.appMulti
        val direto = if (m?.classe != null && m.extra != null) Intent(Intent.ACTION_MAIN).setClassName(pacote, m.classe!!).putExtra(m.extra, m.jogoId) else null
        val ok = listOfNotNull(direto, app.packageManager.getLaunchIntentForPackage(pacote)).any { i ->
            try { iniciar(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
        }
        if (ok) {
            uso.edit().putLong(id, System.currentTimeMillis()).apply()
            if (m != null) meus.edit().putBoolean(id, true).apply()
        }
        return ok
    }

    /** Última vez que o jogador abriu (0 se nunca). */
    fun jogadoEm(id: String): Long = uso.getLong(id, 0L)
    fun usoDe(id: String): Long = maxOf(uso.getLong(id, 0L), uso.getLong("instalado:$id", 0L))

    fun notaDe(id: String): Nota? = Nota.de(notas.getString(id, null))
    fun anotar(id: String, nota: Nota?) { notas.edit().apply { if (nota == null) remove(id) else putString(id, nota.name) }.apply(); escopo.launch { republicar() } }

    /* ------------------------------------------------------------ imagens */

    /** Temos chave de alguma fonte de capa. Sem chave, nada é pedido. */
    private val temAlgumaChave: Boolean get() = temSteamGridDb || temIgdb

    /** Tem a chave do SteamGridDB. */
    val temSteamGridDb: Boolean get() = capasSgdb.chave.isNotEmpty()

    /** Tem o Client ID e o Client Secret do IGDB. */
    val temIgdb: Boolean get() = igdb.configurado

    /** Client ID do IGDB, pra preencher o campo de Ajustes. */
    val igdbId: String get() = igdb.id

    /** Credenciais do IGDB (vazias removem). Troca o que já foi pedido e volta a buscar as capas e artes. */
    fun usarIgdb(id: String, segredo: String) {
        igdb.configurar(id, segredo)
        capasPedidas.clear()
        artesPedidas.clear()
        if (!igdb.configurado) synchronized(lock) { igdbDe.clear() }
        republicar()
    }

    /**
     * Pede a capa uma vez por recomp, quando o robô não achou ou a dele é de outro console (provisória).
     * Consulta as fontes que têm chave: SteamGridDB e IGDB.
     */
    fun pedirCapa(id: String) {
        if (!temAlgumaChave || !capasPedidas.add(id)) return
        escopo.launch {
            val p = port(id) ?: return@launch
            if (p.capaUrl != null && synchronized(lock) { id !in provisorias }) return@launch
            limiteCapas.withPermit {
                val ambiguo = p.mesmoNome.isNotEmpty()
                val capa = if (temSteamGridDb) capasSgdb.buscar(p.titulo, p.ano, ambiguo)?.capa else null
                // o IGDB só entra quando a primeira fonte não tem: ele aceita poucos pedidos por segundo
                val jogo = if (capa == null && temIgdb) igdb.buscar(p.titulo, p.ano, ambiguo) else null
                if (capa == null && jogo == null) return@withPermit
                synchronized(lock) { capa?.let { capasAuto[id] = it }; jogo?.let { igdbDe[id] = it } }
                republicarLogo()
            }
        }
    }

    /** A arte grande, o logo e as imagens oficiais, uma vez por recomp, nas fontes com chave. Republica quando chega. */
    fun pedirArtes(id: String) {
        if (!temAlgumaChave || !artesPedidas.add(id)) return
        escopo.launch {
            val p = port(id) ?: return@launch
            val ambiguo = p.mesmoNome.isNotEmpty()
            if (temSteamGridDb) launch { capasSgdb.buscar(p.titulo, p.ano, ambiguo)?.let { capasSgdb.artes(it.id) }?.let { a -> synchronized(lock) { artesDe[id] = a }; republicarLogo() } }
            if (temIgdb) igdb.buscar(p.titulo, p.ano, ambiguo)?.let { j -> synchronized(lock) { igdbDe[id] = j }; republicarLogo() }
        }
    }

    /** O jogo que a busca automática usa pra essa recomp: id no SteamGridDB e jogo do IGDB, o que houver. Nulo se nenhuma fonte achou. */
    suspend fun jogoDaCapa(id: String): JogoAchado? = withContext(Dispatchers.IO) {
        val p = port(id) ?: return@withContext null
        val ambiguo = p.mesmoNome.isNotEmpty()
        val sgdb = if (temSteamGridDb) capasSgdb.buscar(p.titulo, p.ano, ambiguo) else null
        val jogo = if (temIgdb) igdb.buscar(p.titulo, p.ano, ambiguo) else null
        if (sgdb == null && jogo == null) null else JogoAchado(p.titulo, p.ano ?: jogo?.ano, sgdb?.id, jogo, sgdb?.capa)
    }

    /** Jogos pela busca livre, nas fontes com chave (SteamGridDB e IGDB), juntados por nome normalizado e ano. Até 12, mais parecidos primeiro. Vazio sem chave ou sem rede. */
    suspend fun procurarJogos(nome: String): List<JogoAchado> = withContext(Dispatchers.IO) {
        val consulta = nome.trim()
        if (consulta.isEmpty()) return@withContext emptyList()
        val sgdb = if (temSteamGridDb) capasSgdb.procurar(consulta) else emptyList()
        val restantes = (if (temIgdb) igdb.pesquisar(consulta) else emptyList()).toMutableList()
        val achados = sgdb.map { c ->
            val par = restantes.firstOrNull { mesmoJogo(c.nome, c.ano, it.nome, it.ano) }?.also { restantes.remove(it) }
            JogoAchado(c.nome, c.ano ?: par?.ano, c.id, par, null)
        } + restantes.map { JogoAchado(it.nome, it.ano, null, it, null) }
        achados.sortedByDescending { Casamento.pontuar(consulta, it.nome) ?: 0.0 }.take(MAXIMO_BUSCA)
    }

    private fun mesmoJogo(a: String, anoA: Int?, b: String, anoB: Int?): Boolean =
        Casamento.normalizar(a) == Casamento.normalizar(b) && (anoA == null || anoB == null || anoA == anoB)

    /**
     * As capas que o jogador pode escolher pra essa recomp, sem repetir: a do catálogo, as do SteamGridDB
     * (até 24, por nota) e a do IGDB. `j` vem de [procurarJogos] ou [jogoDaCapa].
     */
    suspend fun capasDe(id: String, j: JogoAchado?): List<CapaPossivel> = withContext(Dispatchers.IO) {
        val achadas = LinkedHashMap<String, CapaPossivel>()
        fun adicionar(c: CapaPossivel) { achadas.putIfAbsent(c.url, c) }
        port(id)?.capaUrl?.let { adicionar(CapaPossivel(it, it, "Catálogo")) }
        j?.sgdbId?.takeIf { temSteamGridDb }?.let { capasSgdb.grades(it).forEach(::adicionar) }
        j?.igdb?.capa?.let { adicionar(CapaPossivel(it, it, "IGDB")) }
        achadas.values.toList()
    }

    /** A capa que apareceria sem escolha nenhuma do jogador. */
    fun capaAutomatica(id: String): String? = synchronized(lock) { port(id)?.let { OrdemDaCapa.escolher(null, it.capaUrl, id in provisorias, capasAuto[id], igdbDe[id]?.capa) } }

    /** A capa que o jogador escolheu pra essa recomp, ou nulo (automática). */
    fun capaEscolhida(id: String): String? = escolhidas.getString(id, null)

    /**
     * Capa escolhida pra esses ids (um jogo pode ter várias recomps). `url` nulo volta à automática.
     * Só https. A imagem é copiada pro aparelho, e a cópia de uma capa que nenhum id usa mais é apagada.
     */
    fun escolherCapa(ids: List<String>, url: String?) {
        if (url != null && !url.startsWith("https://")) return
        val antigas = ids.mapNotNull { escolhidas.getString(it, null) }.toSet()
        escolhidas.edit().apply { ids.forEach { if (url == null) remove(it) else putString(it, url) } }.apply()
        escopo.launch {
            if (url != null) imagens.fixar(url)
            val usadas = escolhidas.all.values.filterIsInstance<String>().toSet()
            (antigas - usadas).forEach(imagens::soltar)
            republicar()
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
        val dono = pacotes.donoDe(pacote)?.takeIf { d -> base.any { it.unidade == d } } ?: base.filter { it.pacote == pacote }.maxByOrNull { it.estrelas ?: -1 }?.unidade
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
                val r = maisNova(releasesNovas[a.id], a.info.release)
                AppNaTela(
                    a.id, a.nome, Plataformas.nome(a.plataforma), a.repo?.let { "https://github.com/$it" } ?: a.pagina, instalavel = a.repo != null && r != null,
                    instalado = i != null, atualizar = i != null && temAtualizacao(a.info.pacote, i, r), progresso = baixando[a.id],
                    tamanho = Tamanhos.formatar(i?.bytes ?: r?.tamanhoBytes ?: 0L), jogos = lista.filter { it.port.appMulti?.id == a.id },
                )
            }
            _estado.value = EstadoCatalogo.Pronto(lista, apps, atualizadoEm)
        }
    }

    private fun temAtualizacao(pacote: String?, i: Pacotes.Instalado, r: Release?): Boolean =
        r != null && pacote?.let(pacotes::releaseDe).let { feita -> Atualizacao.existe(i.codigo, r.codigo, feita?.first, r.tag, feita?.second, r.publicadoEm) }

    /** Estado e selo de uma recomp a partir dos fatos. Chamado com o lock. */
    private fun montar(p0: Port, i: Pacotes.Instalado?, agora: Long): PortNaTela {
        val r = releaseDe(p0)
        val pacote = pacoteDe(p0)
        // ter o app de vários jogos não é ter os 153 jogos: só os que o jogador escolheu
        val meu = i != null && (p0.appMulti == null || meus.getBoolean(p0.id, false))
        val atualizar = i != null && temAtualizacao(pacote, i, r)
        val jogo = igdbDe[p0.id]
        val artes = jogo?.artesDePaisagem.orEmpty()
        val larga = artesDe[p0.id]?.fundo; val daSteam = Artes.daSteam(p0.capaUrl)
        val p = p0.copy(
            pacote = pacote, versaoMaisNova = r?.let { it.versao ?: Versoes.semV(it.tag) },
            tamanho = Tamanhos.formatar(i?.bytes ?: r?.tamanhoBytes ?: 0L),
            capaUrl = OrdemDaCapa.escolher(capaEscolhida(p0.id), p0.capaUrl, p0.id in provisorias, capasAuto[p0.id], jogo?.capa),
            capturas = Galeria.montar(artes, p0.capturas, jogo?.telas.orEmpty(), larga),
            fundo = Galeria.fundo(artes, larga, daSteam?.fundo, p0.capturas), fundoOficial = artes.isNotEmpty() || larga != null || daSteam != null, logo = artesDe[p0.id]?.logo ?: daSteam?.logo,
            atualizadoEm = r?.publicadoEm ?: p0.atualizadoEm,
        )
        val v = Selos.calcular(p.avaliacao, p.requisitos, aparelho, notaDe(p.id))
        val progresso = baixando[p.unidade]
        val estado = when {
            progresso != null -> Estado.BAIXANDO
            // a versão só entra na conta quando há mesmo atualização
            else -> Prontidao.calcular(Fatos(meu, i?.versao, if (atualizar) "nova" else i?.versao, Arquivo.CONFERIDO, v?.impede != true || meu))
        }
        return PortNaTela(p, estado, if (meu) i?.versao else null, progresso, v, Selos.avisoDeMemoria(p.requisitos, aparelho))
    }

    /** Wi-Fi ou outra rede sem limite de dados. */
    private fun semCusto(): Boolean = (app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).let { it.activeNetwork != null && !it.isActiveNetworkMetered }
}

private const val RAIZ = "@raiz" // id de port nunca começa com @

/** Nome de pasta a partir do título: sem os caracteres que o Android recusa, curto. */
internal fun nomeDaPasta(titulo: String) = titulo.replace(":", " -").replace(Regex("[\\\\/*?\"<>|]"), "").replace(Regex("\\s+"), " ").trim().trimStart('.').take(60).ifEmpty { "Jogo" }
