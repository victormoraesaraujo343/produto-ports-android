package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtesTest {
    @Test fun `a capa da biblioteca da Steam leva a arte larga e ao logo`() {
        val a = Artes.daSteam("https://cdn.cloudflare.steamstatic.com/steam/apps/1769170/library_600x900.jpg")!!
        assertEquals("https://cdn.cloudflare.steamstatic.com/steam/apps/1769170/library_hero.jpg", a.fundo)
        assertEquals("https://cdn.cloudflare.steamstatic.com/steam/apps/1769170/logo.png", a.logo)
    }

    @Test fun `outra capa, ou nenhuma, nao leva a nada`() {
        assertNull(Artes.daSteam("https://cdn.cloudflare.steamstatic.com/steam/apps/10/capsule_616x353.jpg"))
        assertNull(Artes.daSteam("https://raw.githubusercontent.com/libretro-thumbnails/x.png"))
        assertNull(Artes.daSteam(null))
    }

    @Test fun `acha a chave do SteamGridDB no meio do texto, e so ela`() {
        val k = "0123456789abcdef0123456789abcdef"
        assertEquals(k, Artes.chaveEm(" chave: ${k.uppercase()} \n"))
        assertNull(Artes.chaveEm("0123456789abcdef"))
        assertNull(Artes.chaveEm("x${k}0"))
    }
}
