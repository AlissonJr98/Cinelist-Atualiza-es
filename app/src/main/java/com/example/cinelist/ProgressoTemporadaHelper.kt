package com.example.cinelist

sealed class ResultadoAvancoEpisodio {
    data class Avancado(
        val midia: Midia,
        val temporada: Int,
        val episodio: Int,
        val totalEpisodiosTemporada: Int?
    ) : ResultadoAvancoEpisodio()

    data class FimDeTemporada(
        val midia: Midia,
        val temporadaAtual: Int,
        val episodioFinal: Int,
        val proximaTemporada: Int,
        val proximaTemporadaJaLancada: Boolean,
        val dataEstreiaProximaTemporada: String?
    ) : ResultadoAvancoEpisodio()

    data class UltimoEpisodioSerie(
        val midia: Midia,
        val temporadaAtual: Int,
        val episodioFinal: Int
    ) : ResultadoAvancoEpisodio()

    data class BloqueadoNaoLancado(
        val midia: Midia,
        val mensagem: String
    ) : ResultadoAvancoEpisodio()
}

data class DecisaoAvancoEpisodio(
    val novoEpisodioParaSalvar: Int?,
    val resultado: ResultadoAvancoEpisodio
)

object ProgressoTemporadaHelper {

    /**
     * Calcula de forma determinística e segura o avanço de +1 episódio para uma série,
     * respeitando a quantidade real de episódios da temporada e o número real de temporadas na API TMDB.
     */
    fun avaliarAvancoEpisodio(
        midia: Midia,
        detalhesApi: TmdbDetalhesEstendidos?,
        hojeIso: String = LancamentoMidiaHelper.dataHojeIso()
    ): DecisaoAvancoEpisodio {
        val tempAtual = midia.temporadaAtual.coerceAtLeast(1)
        val epAtual = midia.episodioAtual.coerceAtLeast(0)

        // 1. Verifica se a série inteira ainda não foi lançada
        val statusLancamento = LancamentoMidiaHelper.avaliarLancamento(
            detalhesApi = detalhesApi,
            dataLancamentoFallback = midia.dataLancamento,
            hojeIso = hojeIso
        )
        if (!statusLancamento.lancado) {
            return DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = null,
                resultado = ResultadoAvancoEpisodio.BloqueadoNaoLancado(
                    midia = midia,
                    mensagem = "⏳ Série ainda não lançada! ${LancamentoMidiaHelper.textoAvisoEstreia(statusLancamento)}"
                )
            )
        }

        // Sem dados da API (ex: offline ou item manual sem idTmdb): avança normalmente
        if (detalhesApi == null) {
            val proximoEp = epAtual + 1
            return DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = proximoEp,
                resultado = ResultadoAvancoEpisodio.Avancado(
                    midia = midia,
                    temporada = tempAtual,
                    episodio = proximoEp,
                    totalEpisodiosTemporada = null
                )
            )
        }

        val temporadasRegulares = detalhesApi.temporadas
            ?.filter { it.numeroTemporada > 0 }
            ?.sortedBy { it.numeroTemporada }
            .orEmpty()

        val infoTemporadaAtual = temporadasRegulares.firstOrNull { it.numeroTemporada == tempAtual }

        // 2. Verifica se a temporada atual ainda não foi lançada
        if (infoTemporadaAtual != null && LancamentoMidiaHelper.ehDataFutura(infoTemporadaAtual.dataExibicao, hojeIso)) {
            val dataFmt = LancamentoMidiaHelper.formatarDataEstreia(infoTemporadaAtual.dataExibicao)
            val aviso = if (!dataFmt.isNullOrBlank()) {
                "⏳ Temporada $tempAtual ainda não estreou (prevista para $dataFmt)"
            } else {
                "⏳ Temporada $tempAtual ainda não foi lançada"
            }
            return DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = null,
                resultado = ResultadoAvancoEpisodio.BloqueadoNaoLancado(midia = midia, mensagem = aviso)
            )
        }

        // 3. Descobre a quantidade real de episódios da temporada atual
        val totalEpsTemporada = infoTemporadaAtual?.quantidadeEpisodios?.takeIf { it > 0 }
            ?: if (detalhesApi.totalTemporadasReais <= 1 && detalhesApi.totalEpisodios > 0) detalhesApi.totalEpisodios else null

        if (totalEpsTemporada == null) {
            val proximoEp = epAtual + 1
            return DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = proximoEp,
                resultado = ResultadoAvancoEpisodio.Avancado(
                    midia = midia,
                    temporada = tempAtual,
                    episodio = proximoEp,
                    totalEpisodiosTemporada = null
                )
            )
        }

        val proximoEp = (epAtual + 1).coerceAtMost(totalEpsTemporada)
        val precisaSalvarEp = proximoEp != epAtual

        // 4. Ainda há episódios nesta temporada (não chegou no último)
        if (epAtual + 1 < totalEpsTemporada) {
            return DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = proximoEp,
                resultado = ResultadoAvancoEpisodio.Avancado(
                    midia = midia,
                    temporada = tempAtual,
                    episodio = proximoEp,
                    totalEpisodiosTemporada = totalEpsTemporada
                )
            )
        }

        // 5. Chegou ao último episódio (ou estava além do limite por erro anterior e foi travado no máximo real)
        val proximaTemporadaInfo = temporadasRegulares.firstOrNull { it.numeroTemporada > tempAtual && it.quantidadeEpisodios > 0 }
            ?: temporadasRegulares.firstOrNull { it.numeroTemporada > tempAtual }
        val totalTemporadasApi = maxOf(
            detalhesApi.totalTemporadasReais,
            temporadasRegulares.maxOfOrNull { it.numeroTemporada } ?: tempAtual
        )

        val existeProximaTemporada = proximaTemporadaInfo != null || tempAtual < totalTemporadasApi
        return if (existeProximaTemporada) {
            val numeroProxima = proximaTemporadaInfo?.numeroTemporada ?: (tempAtual + 1)
            val proxNaoLancada = proximaTemporadaInfo != null &&
                LancamentoMidiaHelper.ehDataFutura(proximaTemporadaInfo.dataExibicao, hojeIso)
            val dataEstreiaProx = LancamentoMidiaHelper.formatarDataEstreia(proximaTemporadaInfo?.dataExibicao)

            DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = if (precisaSalvarEp) totalEpsTemporada else null,
                resultado = ResultadoAvancoEpisodio.FimDeTemporada(
                    midia = midia.copy(episodioAtual = totalEpsTemporada),
                    temporadaAtual = tempAtual,
                    episodioFinal = totalEpsTemporada,
                    proximaTemporada = numeroProxima,
                    proximaTemporadaJaLancada = !proxNaoLancada,
                    dataEstreiaProximaTemporada = dataEstreiaProx
                )
            )
        } else {
            DecisaoAvancoEpisodio(
                novoEpisodioParaSalvar = if (precisaSalvarEp) totalEpsTemporada else null,
                resultado = ResultadoAvancoEpisodio.UltimoEpisodioSerie(
                    midia = midia.copy(episodioAtual = totalEpsTemporada),
                    temporadaAtual = tempAtual,
                    episodioFinal = totalEpsTemporada
                )
            )
        }
    }
}
