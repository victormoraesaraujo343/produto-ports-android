package app.ports.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmuladorTest {
    @Test fun `emuladores do catalogo`() {
        assertTrue(Emulador.eh("Flycast is a multiplatform Sega Dreamcast, Naomi, Naomi 2 and Atomiswave emulator"))
        assertTrue(Emulador.eh("A fork of the Azahar 3DS emulator with extra features"))
    }

    @Test fun `recomp que diz nao ser emulador fica`() {
        assertFalse(Emulador.eh("Metroid: Samus Returns without an emulator: the game's code recompiled"))
        assertFalse(Emulador.eh("Wind Waker HD recompiled for Android (native ARM + Vulkan, no emulator)"))
        assertFalse(Emulador.eh("the Xbox 360 game statically recompiled to x64 (not an emulator)"))
        assertFalse(Emulador.eh("Native ARM64, for Android handhelds. No emulation."))
    }
}
