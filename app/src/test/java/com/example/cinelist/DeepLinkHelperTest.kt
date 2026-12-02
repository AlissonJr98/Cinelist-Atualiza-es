package com.example.cinelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkHelperTest {

    @Test
    fun gerarUrlMidia_filmeESerie_geraAppLinkSemGithub() {
        val urlFilme = DeepLinkHelper.gerarUrlMidia(idTmdb = 550, tipo = "Filme")
        assertEquals("https://cinelist-b88e7.web.app/midia/550/filme", urlFilme)
        assertFalse(urlFilme.contains("github.com"))

        val urlSerie = DeepLinkHelper.gerarUrlMidia(idTmdb = 1399, tipo = "Série")
        assertEquals("https://cinelist-b88e7.web.app/midia/1399/serie", urlSerie)

        val urlSerieIngles = DeepLinkHelper.gerarUrlMidia(idTmdb = 1399, tipo = "Series", ehSerieExplicito = true)
        assertEquals("https://cinelist-b88e7.web.app/midia/1399/serie", urlSerieIngles)
    }

    @Test
    fun extrairMidiaDeUrl_appLinkHttps_retornaIdETipoCorretos() {
        val filme = DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia/550/filme")
        assertEquals(DeepLinkMidia(id = 550, tipo = "Filme"), filme)

        val serie = DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia/1399/serie")
        assertEquals(DeepLinkMidia(id = 1399, tipo = "Serie"), serie)

        val query = DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia?id=27205&tipo=filme")
        assertEquals(DeepLinkMidia(id = 27205, tipo = "Filme"), query)
    }

    @Test
    fun extrairMidiaDeUrl_esquemaCustomizadoCinelist_retornaIdETipoCorretos() {
        val detalhes = DeepLinkHelper.extrairMidiaDeUrl("cinelist://detalhes/603/Filme")
        assertEquals(DeepLinkMidia(id = 603, tipo = "Filme"), detalhes)

        val serieWidget = DeepLinkHelper.extrairMidiaDeUrl("cinelist://detalhes/1396/Série")
        assertEquals(DeepLinkMidia(id = 1396, tipo = "Serie"), serieWidget)

        val anime = DeepLinkHelper.extrairMidiaDeUrl("cinelist://midia/37854/Anime")
        assertEquals(DeepLinkMidia(id = 37854, tipo = "Serie"), anime)
    }

    @Test
    fun extrairMidiaDeUrl_urlsInvalidasOuIdNegativo_retornaNull() {
        assertNull(DeepLinkHelper.extrairMidiaDeUrl(null))
        assertNull(DeepLinkHelper.extrairMidiaDeUrl(""))
        assertNull(DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia/0/filme"))
        assertNull(DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia/-10/filme"))
        assertNull(DeepLinkHelper.extrairMidiaDeUrl("javascript:alert(1)"))
        assertNull(DeepLinkHelper.extrairMidiaDeUrl("https://cinelist-b88e7.web.app/midia/abc/filme"))
    }

    @Test
    fun gerarTextoFormatado_compartilhamentoContemLinkDaMidiaENaoGithub() {
        val dados = DadosCompartilhamentoMidia(
            idTmdb = 550,
            titulo = "Clube da Luta",
            tipo = "Filme",
            ehSerie = false,
            ano = "1999",
            nota = 5
        )
        val texto = MidiaShareHelper.gerarTextoFormatado(dados)
        assertTrue(texto.contains("https://cinelist-b88e7.web.app/midia/550/filme"))
        assertFalse(texto.contains("github.com"))
    }
}
