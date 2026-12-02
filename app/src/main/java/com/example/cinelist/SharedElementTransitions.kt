package com.example.cinelist

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Garante chaves de SharedElement 100% únicas por seção/carrossel e índice,
 * evitando colisão quando a mesma mídia aparece simultaneamente em múltiplos
 * carrosséis (ex: "Meus Favoritos" + "Quero Assistir" ou "Onde parei" + "Continuar Assistindo").
 */
object SharedPosterTransitionManager {
    private val ultimasChavesPorId = ConcurrentHashMap<Int, String>()

    fun criarChaveUnica(escopo: String, idTmdb: Int, index: Int = 0): String {
        if (escopo.isBlank() || idTmdb <= 0) return ""
        return "poster_${escopo}_${idTmdb}_$index"
    }

    fun registrarOrigem(idTmdb: Int, chaveUnica: String) {
        if (idTmdb > 0 && chaveUnica.isNotBlank()) {
            ultimasChavesPorId[idTmdb] = chaveUnica
        }
    }

    fun obterChaveDestino(idTmdb: Int): String {
        if (idTmdb <= 0) return ""
        return ultimasChavesPorId[idTmdb].orEmpty()
    }
}

/**
 * Modificador para aplicar Shared Element Transition em pôsteres de filmes/séries.
 * Faz com que a imagem do pôster transicione suavemente entre a tela de origem (Lista, Destaques, etc.)
 * e a tela de destino (TelaDetalhes), expandindo de forma cinematográfica.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPosterElement(key: String): Modifier {
    if (key.isBlank()) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalNavAnimatedVisibilityScope.current ?: return this

    val boundsTransform = BoundsTransform { _, _ ->
        spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        )
    }

    return with(sharedScope) {
        this@sharedPosterElement.sharedElement(
            state = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedScope,
            boundsTransform = boundsTransform
        )
    }
}
