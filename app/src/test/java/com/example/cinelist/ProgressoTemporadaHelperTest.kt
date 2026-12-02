package com.example.cinelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressoTemporadaHelperTest {

    private val hojeFixo = "2026-12-01"

    private val detalhesSerieCom6Temporadas = TmdbDetalhesEstendidos(
        id = 79744,
        titulo = "O Novato",
        dataLancamento = "2018-10-16",
        totalTemporadas = 6,
        totalEpisodios = 108,
        statusSerieApi = "Returning Series",
        temporadas = listOf(
            TmdbTemporadaItem(numeroTemporada = 5, quantidadeEpisodios = 22, dataExibicao = "2022-09-25"),
            TmdbTemporadaItem(numeroTemporada = 6, quantidadeEpisodios = 10, dataExibicao = "2024-02-20")
        )
    )

    @Test
    fun avancarEpisodio_antesDoUltimo_avancaNormalmenteDentroDoLimite() {
        val midia = Midia(id = 1, idTmdb = 79744, titulo = "O Novato", tipo = "Série", temporadaAtual = 5, episodioAtual = 10)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesSerieCom6Temporadas, hojeIso = hojeFixo)

        assertEquals(11, decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.Avancado)
        val res = decisao.resultado as ResultadoAvancoEpisodio.Avancado
        assertEquals(5, res.temporada)
        assertEquals(11, res.episodio)
        assertEquals(22, res.totalEpisodiosTemporada)
    }

    @Test
    fun avancarEpisodio_chegaNoUltimoDaTemporada_avisaNovaTemporada() {
        val midia = Midia(id = 1, idTmdb = 79744, titulo = "O Novato", tipo = "Série", temporadaAtual = 5, episodioAtual = 21)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesSerieCom6Temporadas, hojeIso = hojeFixo)

        assertEquals(22, decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.FimDeTemporada)
        val res = decisao.resultado as ResultadoAvancoEpisodio.FimDeTemporada
        assertEquals(5, res.temporadaAtual)
        assertEquals(22, res.episodioFinal)
        assertEquals(6, res.proximaTemporada)
        assertTrue(res.proximaTemporadaJaLancada)
    }

    @Test
    fun avancarEpisodio_acimaDoLimitePorBugAntigo_travaNoMaximoRealEAvisa() {
        // Caso real do print: O Novato T5 Ep. 45 quando T5 só tem 22 episódios
        val midia = Midia(id = 1, idTmdb = 79744, titulo = "O Novato", tipo = "Série", temporadaAtual = 5, episodioAtual = 45)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesSerieCom6Temporadas, hojeIso = hojeFixo)

        assertEquals(22, decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.FimDeTemporada)
        val res = decisao.resultado as ResultadoAvancoEpisodio.FimDeTemporada
        assertEquals(22, res.episodioFinal)
        assertEquals(6, res.proximaTemporada)
    }

    @Test
    fun avancarEpisodio_ultimoDaUltimaTemporada_avisaConcluirSerie() {
        val midia = Midia(id = 1, idTmdb = 79744, titulo = "O Novato", tipo = "Série", temporadaAtual = 6, episodioAtual = 10)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesSerieCom6Temporadas, hojeIso = hojeFixo)

        assertNull(decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.UltimoEpisodioSerie)
        val res = decisao.resultado as ResultadoAvancoEpisodio.UltimoEpisodioSerie
        assertEquals(6, res.temporadaAtual)
        assertEquals(10, res.episodioFinal)
    }

    @Test
    fun avancarEpisodio_proximaTemporadaAindaNaoLancada_sinalizaEstreiaFutura() {
        val detalhesComT7Futura = TmdbDetalhesEstendidos(
            id = 79744,
            titulo = "O Novato",
            dataLancamento = "2018-10-16",
            totalTemporadas = 7,
            statusSerieApi = "Returning Series",
            temporadas = listOf(
                TmdbTemporadaItem(numeroTemporada = 6, quantidadeEpisodios = 10, dataExibicao = "2024-02-20"),
                TmdbTemporadaItem(numeroTemporada = 7, quantidadeEpisodios = 18, dataExibicao = "2027-01-15")
            )
        )
        val midia = Midia(id = 1, idTmdb = 79744, titulo = "O Novato", tipo = "Série", temporadaAtual = 6, episodioAtual = 9)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesComT7Futura, hojeIso = hojeFixo)

        assertEquals(10, decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.FimDeTemporada)
        val res = decisao.resultado as ResultadoAvancoEpisodio.FimDeTemporada
        assertFalse(res.proximaTemporadaJaLancada)
        assertEquals("15/01/2027", res.dataEstreiaProximaTemporada)
    }

    @Test
    fun avancarEpisodio_serieNaoLancada_bloqueiaAvanco() {
        val detalhesNaoLancada = TmdbDetalhesEstendidos(
            id = 999,
            titulo = "Série Futura",
            dataLancamento = "2027-06-01",
            statusSerieApi = "In Production"
        )
        val midia = Midia(id = 2, idTmdb = 999, titulo = "Série Futura", tipo = "Série", temporadaAtual = 1, episodioAtual = 1)
        val decisao = ProgressoTemporadaHelper.avaliarAvancoEpisodio(midia, detalhesNaoLancada, hojeIso = hojeFixo)

        assertNull(decisao.novoEpisodioParaSalvar)
        assertTrue(decisao.resultado is ResultadoAvancoEpisodio.BloqueadoNaoLancado)
    }
}
