package com.example.cinelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LancamentoMidiaHelperTest {

    private val hojeFixo = "2026-12-01"

    @Test
    fun formatarDataEstreia_isoCompletoESoAno() {
        assertEquals("18/12/2026", LancamentoMidiaHelper.formatarDataEstreia("2026-12-18"))
        assertEquals("05/03/2025", LancamentoMidiaHelper.formatarDataEstreia("2025-03-05T00:00:00Z"))
        assertEquals("2027", LancamentoMidiaHelper.formatarDataEstreia("2027"))
        assertNull(LancamentoMidiaHelper.formatarDataEstreia(""))
        assertNull(LancamentoMidiaHelper.formatarDataEstreia(null))
    }

    @Test
    fun avaliarLancamento_filmeComDataFutura_naoLancado() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 100,
            titulo = "Filme Futuro",
            dataLancamento = "2026-12-20",
            statusSerieApi = "Post Production"
        )
        val status = LancamentoMidiaHelper.avaliarLancamento(detalhes, hojeIso = hojeFixo)
        assertFalse(status.lancado)
        assertEquals("20/12/2026", status.dataFormatada)
        assertEquals(19L, status.diasParaEstreia)
    }

    @Test
    fun avaliarLancamento_serieEmProducaoSemData_naoLancada() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 200,
            titulo = "Série Planejada",
            dataLancamento = null,
            statusSerieApi = "In Production",
            emProducao = true
        )
        val status = LancamentoMidiaHelper.avaliarLancamento(detalhes, hojeIso = hojeFixo)
        assertFalse(status.lancado)
        assertNull(status.dataFormatada)
    }

    @Test
    fun avaliarLancamento_filmeJaLancado_podeConcluir() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 550,
            titulo = "Clube da Luta",
            dataLancamento = "1999-10-15",
            statusSerieApi = "Released"
        )
        val status = LancamentoMidiaHelper.avaliarLancamento(detalhes, hojeIso = hojeFixo)
        assertTrue(status.lancado)
        assertEquals("15/10/1999", status.dataFormatada)
        assertNull(status.diasParaEstreia)
    }

    @Test
    fun temporadaJaLancada_temporadaFuturaOuEpisodiosFuturos_retornaFalse() {
        val serieLancada = TmdbDetalhesEstendidos(
            id = 300,
            titulo = "Série Ativa",
            dataLancamento = "2024-01-10",
            statusSerieApi = "Returning Series"
        )
        val tempFutura = TmdbTemporadaItem(
            numeroTemporada = 2,
            nome = "Temporada 2",
            dataExibicao = "2027-05-01"
        )
        assertFalse(LancamentoMidiaHelper.temporadaJaLancada(serieLancada, tempFutura, emptyList(), hojeIso = hojeFixo))

        val tempSemDataMasEpisodiosFuturos = TmdbTemporadaItem(numeroTemporada = 2, dataExibicao = null)
        val epsFuturos = listOf(
            TmdbEpisodioItem(numeroEpisodio = 1, nome = "Ep 1", dataExibicao = "2026-12-25")
        )
        assertFalse(LancamentoMidiaHelper.temporadaJaLancada(serieLancada, tempSemDataMasEpisodiosFuturos, epsFuturos, hojeIso = hojeFixo))

        val tempLancada = TmdbTemporadaItem(numeroTemporada = 1, dataExibicao = "2024-01-10")
        val epsLancados = listOf(
            TmdbEpisodioItem(numeroEpisodio = 1, nome = "Piloto", dataExibicao = "2024-01-10")
        )
        assertTrue(LancamentoMidiaHelper.temporadaJaLancada(serieLancada, tempLancada, epsLancados, hojeIso = hojeFixo))
    }
}
