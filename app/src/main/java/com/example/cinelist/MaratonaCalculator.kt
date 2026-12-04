package com.example.cinelist

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cache reativo em memória com o total real de episódios por (idTmdb, numeroTemporada),
 * populado automaticamente pela API do TMDB para substituir estimativas nos cards.
 */
object TemporadaInfoCache {
    private val _totaisPorTemporada = MutableStateFlow<Map<Pair<Int, Int>, Int>>(emptyMap())
    val totaisPorTemporada: StateFlow<Map<Pair<Int, Int>, Int>> = _totaisPorTemporada.asStateFlow()

    fun registrarDetalhesSerie(idTmdb: Int, detalhes: TmdbDetalhesEstendidos) {
        if (idTmdb <= 0) return
        val temporadas = detalhes.temporadas?.filter { it.numeroTemporada > 0 && it.quantidadeEpisodios > 0 }.orEmpty()
        if (temporadas.isEmpty()) {
            if (detalhes.totalTemporadasReais <= 1 && detalhes.totalEpisodios > 0) {
                registrarTemporada(idTmdb, 1, detalhes.totalEpisodios)
            }
            return
        }
        val mapaAtual = _totaisPorTemporada.value.toMutableMap()
        var alterou = false
        for (t in temporadas) {
            val chave = idTmdb to t.numeroTemporada
            if (mapaAtual[chave] != t.quantidadeEpisodios) {
                mapaAtual[chave] = t.quantidadeEpisodios
                alterou = true
            }
        }
        if (alterou) {
            _totaisPorTemporada.value = mapaAtual
        }
    }

    fun registrarTemporada(idTmdb: Int, numeroTemporada: Int, totalEpisodios: Int) {
        if (idTmdb <= 0 || numeroTemporada <= 0 || totalEpisodios <= 0) return
        val chave = idTmdb to numeroTemporada
        if (_totaisPorTemporada.value[chave] == totalEpisodios) return
        val novo = _totaisPorTemporada.value.toMutableMap()
        novo[chave] = totalEpisodios
        _totaisPorTemporada.value = novo
    }

    fun obterTotalEpisodios(idTmdb: Int, numeroTemporada: Int): Int? {
        if (idTmdb <= 0 || numeroTemporada <= 0) return null
        return _totaisPorTemporada.value[idTmdb to numeroTemporada]
    }
}

data class ResumoMaratona(
    val episodiosRestantesTemporada: Int,
    val minutosRestantesTemporada: Int,
    val episodiosRestantesSerie: Int,
    val minutosRestantesSerie: Int,
    val diasEmDoisEpsPorDia: Int
)

object MaratonaCalculator {

    fun formatarTempoHorasMinutos(totalMinutos: Int): String {
        val seguro = totalMinutos.coerceAtLeast(0)
        val horas = seguro / 60
        val minutos = seguro % 60
        return when {
            horas > 0 && minutos > 0 -> "${horas}h ${minutos}min"
            horas > 0 -> "${horas}h"
            else -> "${minutos}min"
        }
    }

    fun calcular(
        detalhesApi: TmdbDetalhesEstendidos?,
        temporadaAtual: Int,
        episodioAtual: Int,
        totalEpisodiosTemporadaAtual: Int,
        duracaoMediaEpMin: Int,
        hojeIso: String = LancamentoMidiaHelper.dataHojeIso()
    ): ResumoMaratona? {
        val duracao = duracaoMediaEpMin.coerceAtLeast(1)
        val tempSegura = temporadaAtual.coerceAtLeast(1)
        val totalTempAtual = totalEpisodiosTemporadaAtual.coerceAtLeast(0)
        if (totalTempAtual <= 0) return null

        val assistidosTempAtual = episodioAtual.coerceIn(0, totalTempAtual)
        val restantesTempAtual = (totalTempAtual - assistidosTempAtual).coerceAtLeast(0)

        // Soma episódios de temporadas posteriores já lançadas
        val temporadasPosterioresLancadas = detalhesApi?.temporadas
            ?.filter { temp ->
                temp.numeroTemporada > tempSegura &&
                    temp.quantidadeEpisodios > 0 &&
                    !LancamentoMidiaHelper.ehDataFutura(temp.dataExibicao, hojeIso)
            }
            .orEmpty()

        val epsPosteriores = temporadasPosterioresLancadas.sumOf { it.quantidadeEpisodios }
        val totalRestantesSerie = restantesTempAtual + epsPosteriores
        if (totalRestantesSerie <= 0) return null

        val minTemp = restantesTempAtual * duracao
        val minSerie = totalRestantesSerie * duracao
        val diasDoisPorDia = ((totalRestantesSerie + 1) / 2).coerceAtLeast(1)

        return ResumoMaratona(
            episodiosRestantesTemporada = restantesTempAtual,
            minutosRestantesTemporada = minTemp,
            episodiosRestantesSerie = totalRestantesSerie,
            minutosRestantesSerie = minSerie,
            diasEmDoisEpsPorDia = diasDoisPorDia
        )
    }
}
