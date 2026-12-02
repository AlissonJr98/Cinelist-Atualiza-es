package com.example.cinelist

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class StatusLancamentoMidia(
    val lancado: Boolean,
    val dataIso: String?,
    val dataFormatada: String?,
    val diasParaEstreia: Long?
)

object LancamentoMidiaHelper {

    private val STATUS_NAO_LANCADOS_TMDB = setOf(
        "rumored",
        "planned",
        "in production",
        "post production",
        "pilot"
    )

    private val REGEX_DATA_ISO = Regex("^(\\d{4})-(\\d{2})-(\\d{2})")
    private val REGEX_ANO = Regex("^(\\d{4})")

    /**
     * Retorna a data atual no formato yyyy-MM-dd (fuso local do dispositivo).
     */
    fun dataHojeIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Calendar.getInstance().time)
    }

    /**
     * Verifica se uma string de data ISO (yyyy-MM-dd) está no futuro em relação a [hojeIso].
     */
    fun ehDataFutura(dataIso: String?, hojeIso: String = dataHojeIso()): Boolean {
        val limpa = extrairDataIsoLimpa(dataIso) ?: return false
        return limpa > hojeIso
    }

    /**
     * Extrai yyyy-MM-dd de uma string (ex: "2026-12-18" ou "2026-12-18T00:00:00Z").
     */
    fun extrairDataIsoLimpa(dataBruta: String?): String? {
        if (dataBruta.isNullOrBlank()) return null
        val match = REGEX_DATA_ISO.find(dataBruta.trim()) ?: return null
        return match.value
    }

    /**
     * Calcula quantos dias faltam para uma data futura (retorna null se já passou ou for inválida).
     */
    fun calcularDiasParaEstreia(dataIso: String?, hojeIso: String = dataHojeIso()): Long? {
        val limpa = extrairDataIsoLimpa(dataIso) ?: return null
        if (limpa <= hojeIso) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val dtEstreia = sdf.parse(limpa) ?: return null
            val dtHoje = sdf.parse(hojeIso) ?: return null
            val diffMs = dtEstreia.time - dtHoje.time
            TimeUnit.MILLISECONDS.toDays(diffMs).coerceAtLeast(1L)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formata uma data ISO (yyyy-MM-dd) para dd/MM/yyyy.
     * Caso haja apenas o ano (yyyy), retorna o ano.
     */
    fun formatarDataEstreia(dataBruta: String?): String? {
        if (dataBruta.isNullOrBlank()) return null
        val trimmed = dataBruta.trim()
        val matchCompleto = REGEX_DATA_ISO.find(trimmed)
        if (matchCompleto != null) {
            val ano = matchCompleto.groupValues[1]
            val mes = matchCompleto.groupValues[2]
            val dia = matchCompleto.groupValues[3]
            return "$dia/$mes/$ano"
        }
        val matchAno = REGEX_ANO.find(trimmed)
        return matchAno?.groupValues?.get(1)
    }

    /**
     * Verifica se o campo "status" retornado pela API do TMDB indica obra ainda não lançada.
     */
    fun ehStatusNaoLancadoApi(statusApi: String?): Boolean {
        if (statusApi.isNullOrBlank()) return false
        return STATUS_NAO_LANCADOS_TMDB.contains(statusApi.trim().lowercase(Locale.US))
    }

    /**
     * Avalia de forma completa se a mídia (filme ou série) já foi lançada,
     * combinando o status oficial da API do TMDB e a data de estreia.
     */
    fun avaliarLancamento(
        detalhesApi: TmdbDetalhesEstendidos?,
        dataLancamentoFallback: String? = null,
        hojeIso: String = dataHojeIso()
    ): StatusLancamentoMidia {
        val dataEfetiva = detalhesApi?.dataLancamento?.takeIf { it.isNotBlank() }
            ?: dataLancamentoFallback?.takeIf { it.isNotBlank() }

        val statusNaoLancado = ehStatusNaoLancadoApi(detalhesApi?.statusSerieApi)
        val dataFutura = ehDataFutura(dataEfetiva, hojeIso)
        val semDataEProducao = dataEfetiva.isNullOrBlank() &&
            detalhesApi != null &&
            (detalhesApi.emProducao == true || statusNaoLancado)

        val lancado = !statusNaoLancado && !dataFutura && !semDataEProducao
        val dias = if (!lancado) calcularDiasParaEstreia(dataEfetiva, hojeIso) else null

        return StatusLancamentoMidia(
            lancado = lancado,
            dataIso = extrairDataIsoLimpa(dataEfetiva) ?: dataEfetiva,
            dataFormatada = formatarDataEstreia(dataEfetiva),
            diasParaEstreia = dias
        )
    }

    /**
     * Verifica se uma temporada específica já foi lançada (usando data da temporada e/ou episódios da API).
     */
    fun temporadaJaLancada(
        detalhesApi: TmdbDetalhesEstendidos?,
        temporada: TmdbTemporadaItem?,
        episodiosTemporada: List<TmdbEpisodioItem> = emptyList(),
        hojeIso: String = dataHojeIso()
    ): Boolean {
        val statusGeral = avaliarLancamento(detalhesApi, hojeIso = hojeIso)
        if (!statusGeral.lancado) return false

        // Se a temporada tem data de exibição futura, ainda não estreou
        if (ehDataFutura(temporada?.dataExibicao, hojeIso)) return false

        // Se temos episódios carregados da API com data de exibição, verifica se ao menos 1 já foi exibido
        val datasEpisodios = episodiosTemporada.mapNotNull { extrairDataIsoLimpa(it.dataExibicao) }
        if (datasEpisodios.isNotEmpty()) {
            val algumEpisodioExibido = datasEpisodios.any { it <= hojeIso }
            if (!algumEpisodioExibido) return false
        }

        return true
    }

    /**
     * Verifica se um episódio individual já foi ao ar.
     */
    fun episodioJaLancado(episodio: TmdbEpisodioItem, hojeIso: String = dataHojeIso()): Boolean {
        if (ehDataFutura(episodio.dataExibicao, hojeIso)) return false
        return true
    }

    /**
     * Monta texto descritivo para aviso de estreia futura.
     */
    fun textoAvisoEstreia(status: StatusLancamentoMidia): String {
        val data = status.dataFormatada
        val dias = status.diasParaEstreia
        return when {
            !data.isNullOrBlank() && dias != null && dias == 1L -> "Estreia amanhã ($data)"
            !data.isNullOrBlank() && dias != null && dias > 1L -> "Estreia em $data (faltam $dias dias)"
            !data.isNullOrBlank() -> "Estreia prevista: $data"
            else -> "Ainda não lançado (em produção)"
        }
    }
}
