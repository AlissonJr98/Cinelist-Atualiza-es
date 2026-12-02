package com.example.cinelist

import android.net.Uri

data class DeepLinkMidia(
    val id: Int,
    val tipo: String // "Filme" ou "Serie"
)

object DeepLinkHelper {
    const val DOMINIO_APP_LINK = "cinelist-b88e7.web.app"
    const val BASE_URL_COMPARTILHAMENTO = "https://$DOMINIO_APP_LINK"

    fun ehTipoSerie(tipo: String?): Boolean {
        if (tipo.isNullOrBlank()) return false
        val normalizado = tipo.trim().lowercase()
        return normalizado.contains("serie") ||
            normalizado.contains("série") ||
            normalizado.contains("series") ||
            normalizado == "tv" ||
            normalizado.contains("anime") ||
            normalizado.contains("novela") ||
            normalizado.contains("dorama")
    }

    fun normalizarTipoRota(tipo: String?): String {
        return if (ehTipoSerie(tipo)) "Serie" else "Filme"
    }

    fun gerarUrlMidia(idTmdb: Int, tipo: String?, ehSerieExplicito: Boolean? = null): String {
        if (idTmdb <= 0) return BASE_URL_COMPARTILHAMENTO
        val ehSerie = ehSerieExplicito ?: ehTipoSerie(tipo)
        val slugTipo = if (ehSerie) "serie" else "filme"
        return "$BASE_URL_COMPARTILHAMENTO/midia/$idTmdb/$slugTipo"
    }

    fun extrairMidiaDeUri(uri: Uri?): DeepLinkMidia? {
        if (uri == null) return null
        return extrairMidiaDeUrl(uri.toString())
    }

    /**
     * Faz o parsing seguro de URLs de deep link suportadas pelo CineList:
     * - cinelist://detalhes/{id}/{tipo}
     * - cinelist://midia/{id}/{tipo}
     * - https://cinelist-b88e7.web.app/midia/{id}/{tipo}
     * - https://cinelist-b88e7.web.app/detalhes/{id}/{tipo}
     * - https://cinelist-b88e7.web.app/midia?id={id}&tipo={tipo}
     * - https://alissonjr98.github.io/Cinelist-Atualiza-es/midia/{id}/{tipo}
     */
    fun extrairMidiaDeUrl(url: String?): DeepLinkMidia? {
        if (url.isNullOrBlank()) return null
        val limpa = url.trim()

        val esquema = limpa.substringBefore("://", "").lowercase()
        if (esquema != "cinelist" && esquema != "https" && esquema != "http") return null

        val semEsquema = limpa.substringAfter("://", "")
        if (semEsquema.isBlank()) return null

        val semFragmento = semEsquema.substringBefore("#")
        val parteCaminho = semFragmento.substringBefore("?")
        val query = semFragmento.substringAfter("?", "")

        val host = parteCaminho.substringBefore("/").lowercase()
        val segmentos = parteCaminho.substringAfter("/", "")
            .split("/")
            .filter { it.isNotBlank() }

        // 1. Tenta extrair dos query parameters (?id=550&tipo=filme)
        if (query.isNotBlank()) {
            val params = query.split("&").mapNotNull { par ->
                val idx = par.indexOf('=')
                if (idx <= 0) null
                else par.substring(0, idx).lowercase() to par.substring(idx + 1)
            }.toMap()

            val idQuery = params["id"]?.toIntOrNull()
            if (idQuery != null && idQuery > 0) {
                val tipoQuery = params["tipo"] ?: params["type"]
                return DeepLinkMidia(id = idQuery, tipo = normalizarTipoRota(tipoQuery))
            }
        }

        // 2. Esquema customizado: cinelist://detalhes/{id}/{tipo?} ou cinelist://midia/{id}/{tipo?}
        if (esquema == "cinelist" && (host == "detalhes" || host == "midia")) {
            val id = segmentos.getOrNull(0)?.toIntOrNull() ?: return null
            if (id <= 0) return null
            val tipo = normalizarTipoRota(segmentos.getOrNull(1))
            return DeepLinkMidia(id = id, tipo = tipo)
        }

        // 3. Links HTTPS: busca segmento "midia" ou "detalhes" seguido de {id}/{tipo?}
        val idxMarcador = segmentos.indexOfFirst {
            it.equals("midia", ignoreCase = true) || it.equals("detalhes", ignoreCase = true)
        }
        if (idxMarcador >= 0) {
            val id = segmentos.getOrNull(idxMarcador + 1)?.toIntOrNull() ?: return null
            if (id <= 0) return null
            val tipo = normalizarTipoRota(segmentos.getOrNull(idxMarcador + 2))
            return DeepLinkMidia(id = id, tipo = tipo)
        }

        return null
    }
}
