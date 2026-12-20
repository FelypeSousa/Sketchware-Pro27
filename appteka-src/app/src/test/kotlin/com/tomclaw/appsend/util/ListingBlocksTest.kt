package com.tomclaw.appsend.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingBlocksTest {

    @Test
    fun `forge marker round trips and strips`() {
        val description = ForgeMadeCodec.append("Meu aplicativo.", madeWithForge = true)
        assertEquals(
            "Meu aplicativo.\n\n[forge]sketchware-forge[/forge]",
            description
        )
        assertTrue(ForgeMadeCodec.parse(description))
        assertEquals("Meu aplicativo.", ForgeMadeCodec.strip(description))
        assertEquals(
            "Meu aplicativo.",
            ForgeMadeCodec.append(description, madeWithForge = false)
        )
        assertFalse(ForgeMadeCodec.parse("Meu aplicativo."))
        assertFalse(ForgeMadeCodec.parse(null))
    }

    @Test
    fun `developer reply round trips and strips`() {
        val description = DeveloperReplyCodec.append(
            "Meu aplicativo.",
            "Obrigado pelo retorno!\nCorreção a caminho."
        )
        assertEquals(
            "Obrigado pelo retorno!\nCorreção a caminho.",
            DeveloperReplyCodec.parse(description)
        )
        assertEquals("Meu aplicativo.", DeveloperReplyCodec.strip(description))
        assertEquals("", DeveloperReplyCodec.parse("Meu aplicativo."))
        assertEquals(
            "Meu aplicativo.",
            DeveloperReplyCodec.append(description, "  ")
        )
    }

    @Test
    fun `compose keeps support, forge marker and reply together`() {
        val description = ListingDescriptionCodec.compose(
            description = "Meu aplicativo.",
            support = SupportContacts(email = "dev@example.com"),
            madeWithForge = true,
            developerReply = "Obrigado!",
        )
        assertEquals("dev@example.com", SupportContactsCodec.parse(description).email)
        assertTrue(ForgeMadeCodec.parse(description))
        assertEquals("Obrigado!", DeveloperReplyCodec.parse(description))
        assertEquals("Meu aplicativo.", ListingDescriptionCodec.stripAll(description))
    }

    @Test
    fun `appending one block preserves the others`() {
        val withSupportAndForge = ListingDescriptionCodec.compose(
            description = "Meu aplicativo.",
            support = SupportContacts(email = "dev@example.com"),
            madeWithForge = true,
            developerReply = "",
        )
        val withReply = DeveloperReplyCodec.append(withSupportAndForge, "Obrigado!")
        assertEquals("dev@example.com", SupportContactsCodec.parse(withReply).email)
        assertTrue(ForgeMadeCodec.parse(withReply))
        assertEquals("Obrigado!", DeveloperReplyCodec.parse(withReply))
    }

}
