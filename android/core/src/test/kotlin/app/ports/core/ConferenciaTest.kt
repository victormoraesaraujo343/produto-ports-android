package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConferenciaTest {
    private val nfsmw = PastaDoJogo("nfsmw", null, precisa = listOf("Speed.exe", "GLOBAL/", "d3dx9_26.dll"))
    private val ug2 = PastaDoJogo("Underground2", null, algumDe = listOf(listOf("*.iso"), listOf("default.xbe", "NFSUNDER/")))

    @Test fun `tudo o que o projeto pede esta la, sem ligar pra maiusculas`() {
        assertEquals(Conferido.Pronto, Conferencia.conferir(nfsmw, listOf("speed.exe", "Global/", "GLOBAL/a.bun", "D3DX9_26.DLL", "outro.txt")))
    }

    @Test fun `diz exatamente o que falta`() {
        assertEquals(Conferido.Falta(listOf("GLOBAL/", "d3dx9_26.dll"), emptyList()), Conferencia.conferir(nfsmw, listOf("Speed.exe", "global.txt")))
    }

    @Test fun `um arquivo com o nome de uma pasta nao conta como a pasta`() {
        assertFalse(Conferencia.existe("GLOBAL/", listOf("GLOBAL")))
        assertFalse(Conferencia.existe("Speed.exe", listOf("Speed.exe/")))
    }

    @Test fun `basta uma das alternativas inteira`() {
        assertEquals(Conferido.Pronto, Conferencia.conferir(ug2, listOf("Need for Speed Underground 2 (USA).ISO")))
        assertEquals(Conferido.Pronto, Conferencia.conferir(ug2, listOf("default.xbe", "NFSUNDER/")))
        assertEquals(Conferido.Falta(emptyList(), ug2.algumDe), Conferencia.conferir(ug2, listOf("default.xbe")))
    }

    @Test fun `o asterisco nao atravessa pastas`() {
        assertFalse(Conferencia.existe("*.iso", listOf("sub/jogo.iso")))
        assertTrue(Conferencia.existe("Assets/*.iso", listOf("Assets/", "assets/jogo.iso")))
    }

    @Test fun `pasta vazia e pasta sem lista do que conferir`() {
        assertEquals(Conferido.Vazia, Conferencia.conferir(nfsmw, emptyList()))
        assertEquals(Conferido.TemArquivos, Conferencia.conferir(PastaDoJogo("x", null), listOf("a")))
    }

    @Test fun `quantos niveis olhar e como mostrar um nome com asterisco`() {
        assertEquals(1, nfsmw.fundura)
        assertEquals(5, PastaDoJogo("prey", null, precisa = listOf("Binaries/Danielle/x64/Release/PreyDll.dll", "GameSDK/")).fundura)
        assertEquals("um arquivo .iso", Conferencia.nome("*.iso"))
        assertEquals("Assets/….iso", Conferencia.nome("Assets/*.iso"))
        assertEquals("a pasta GLOBAL", Conferencia.nome("GLOBAL/"))
    }

    @Test fun `o que a lista pede fora da pasta e descartado`() {
        val p = PastaDoJogo.de("nfsu2", null, listOf("SPEED2.EXE", "../fora", "/raiz", "a/../b"), listOf(listOf("../x"), listOf("ok.iso")))!!
        assertEquals(listOf("SPEED2.EXE"), p.precisa)
        assertEquals(listOf(listOf("ok.iso")), p.algumDe)
    }
}
