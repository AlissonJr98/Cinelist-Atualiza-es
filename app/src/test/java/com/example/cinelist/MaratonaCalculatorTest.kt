package com.example.cinelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MaratonaCalculatorTest {

    private val hojeFixo = "2026-12-04"

    @Test
    fun formatarTempoHorasMinutos_formataCorretamente() {
        assertEquals("45min", MaratonaCalculator.formatarTempoHorasMinutos(45))
        assertEquals("2h", MaratonaCalculator.formatarTempoHorasMinutos(120))
        assertEquals("9h 15min", MaratonaCalculator.formatarTempoHorasMinutos(555))
        assertEquals("0min", MaratonaCalculator.formatarTempoHorasMinutos(-5))
    }

    @Test
    fun calcular_temporadaESerieCompleta_ignoraTemporadasFuturas() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 500,
            titulo = "Série Exemplo",
            dataLancamento = "2022-01-10",
            totalTemporadas = 3,
            temporadas = listOf(
                TmdbTemporadaItem(numeroTemporada = 1, quantidadeEpisodios = 10, dataExibicao = "2022-01-10"),
                TmdbTemporadaItem(numeroTemporada = 2, quantidadeEpisodios = 8, dataExibicao = "2024-05-01"),
                TmdbTemporadaItem(numeroTemporada = 3, quantidadeEpisodios = 12, dataExibicao = "2027-08-01") // futura
            )
        )

        // Está no Ep. 4 de 10 da T1 (faltam 6 na T1 + 8 da T2 já lançada = 14 eps; T3 futura ignorada)
        val resumo = MaratonaCalculator.calcular(
            detalhesApi = detalhes,
            temporadaAtual = 1,
            episodioAtual = 4,
            totalEpisodiosTemporadaAtual = 10,
            duracaoMediaEpMin = 45,
            hojeIso = hojeFixo
        )!!

        assertEquals(6, resumo.episodiosRestantesTemporada)
        assertEquals(270, resumo.minutosRestantesTemporada)
        assertEquals(14, resumo.episodiosRestantesSerie)
        assertEquals(630, resumo.minutosRestantesSerie)
        assertEquals(7, resumo.diasEmDoisEpsPorDia)
    }

    @Test
    fun calcular_quandoJaTerminouTudo_retornaNull() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 501,
            titulo = "Minissérie",
            dataLancamento = "2023-01-01",
            totalTemporadas = 1,
            temporadas = listOf(
                TmdbTemporadaItem(numeroTemporada = 1, quantidadeEpisodios = 6, dataExibicao = "2023-01-01")
            )
        )

        val resumo = MaratonaCalculator.calcular(
            detalhesApi = detalhes,
            temporadaAtual = 1,
            episodioAtual = 6,
            totalEpisodiosTemporadaAtual = 6,
            duracaoMediaEpMin = 50,
            hojeIso = hojeFixo
        )
        assertNull(resumo)
    }

    @Test
    fun temporadaInfoCache_registraERecuperaTotaisPorTemporada() {
        val detalhes = TmdbDetalhesEstendidos(
            id = 77777,
            titulo = "Série Cache",
            temporadas = listOf(
                TmdbTemporadaItem(numeroTemporada = 1, quantidadeEpisodios = 8),
                TmdbTemporadaItem(numeroTemporada = 2, quantidadeEpisodios = 13)
            )
        )
        TemporadaInfoCache.registrarDetalhesSerie(77777, detalhes)
        assertEquals(8, TemporadaInfoCache.obterTotalEpisodios(77777, 1))
        assertEquals(13, TemporadaInfoCache.obterTotalEpisodios(77777, 2))
        assertNull(TemporadaInfoCache.obterTotalEpisodios(77777, 3))
    }
}
