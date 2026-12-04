package com.example.cinelist

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class ItemCalendario(
    val serieTitulo: String,
    val capaUrl: String,
    val numeroTemporada: Int,
    val numeroEpisodio: Int,
    val nomeEpisodio: String?,
    val dataExibicaoStr: String,
    val dataExibicaoMillis: Long,
    val idTmdb: Int,
    val tipoItem: String = "SERIE" // "SERIE" ou "FILME"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaCalendario(
    listaDeMidias: List<Midia>,
    onVoltar: () -> Unit,
    onMidiaClique: (Int, String) -> Unit
) {
    val contexto = LocalContext.current
    var itensCalendario by remember { mutableStateOf<List<ItemCalendario>>(emptyList()) }
    var carregando by remember { mutableStateOf(true) }
    var filtroSelecionado by remember { mutableStateOf("TODOS") } // "TODOS", "SERIE", "FILME"

    LaunchedEffect(listaDeMidias) {
        carregando = true
        val listaTemporaria = mutableListOf<ItemCalendario>()
        val hojeMillis = System.currentTimeMillis() - 86400000L // Permite estreias de hoje

        withContext(Dispatchers.IO) {
            fun parseDataMillisSeguro(dataIso: String?): Long {
                val limpa = LancamentoMidiaHelper.extrairDataIsoLimpa(dataIso) ?: return 0L
                return runCatching {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(limpa)?.time ?: 0L
                }.getOrDefault(0L)
            }

            // 1. Processa Séries em "Assistindo" e "Quero Assistir" EM PARALELO
            val seriesMonitoradas = listaDeMidias.filter { midia ->
                val statusEnum = midia.obterStatusEnum()
                (statusEnum == StatusMidia.ASSISTINDO || statusEnum == StatusMidia.QUERO_ASSISTIR) &&
                    !midia.tipo.equals("Filme", ignoreCase = true) &&
                    midia.idTmdb > 0
            }.distinctBy { it.idTmdb }.take(30)

            val resultadosSeries = coroutineScope {
                seriesMonitoradas.map { serie ->
                    async(Dispatchers.IO) {
                        runCatching {
                            val detalhes = RetrofitClient.apiService.obterDetalhesSerieOuAnime(
                                idSerie = serie.idTmdb,
                                idioma = RetrofitClient.idiomaAtual
                            )
                            TemporadaInfoCache.registrarDetalhesSerie(serie.idTmdb, detalhes)
                            val proximoEp = detalhes.proximoEpisodio

                            if (proximoEp != null && !proximoEp.dataExibicao.isNullOrBlank()) {
                                val millis = parseDataMillisSeguro(proximoEp.dataExibicao)
                                if (millis > 0L) {
                                    return@runCatching ItemCalendario(
                                        serieTitulo = serie.titulo,
                                        capaUrl = serie.imagemCapa,
                                        numeroTemporada = proximoEp.numeroTemporada,
                                        numeroEpisodio = proximoEp.numeroEpisodio,
                                        nomeEpisodio = proximoEp.nome,
                                        dataExibicaoStr = proximoEp.dataExibicao,
                                        dataExibicaoMillis = millis,
                                        idTmdb = serie.idTmdb,
                                        tipoItem = "SERIE"
                                    )
                                }
                            }

                            // Fallback: série futura (ex: em "Quero Assistir" que ainda vai estrear)
                            val dataEstreia = detalhes.dataLancamento?.takeIf { it.isNotBlank() } ?: serie.dataLancamento
                            val millisEstreia = parseDataMillisSeguro(dataEstreia)
                            if (millisEstreia >= hojeMillis) {
                                ItemCalendario(
                                    serieTitulo = serie.titulo,
                                    capaUrl = serie.imagemCapa,
                                    numeroTemporada = 1,
                                    numeroEpisodio = 1,
                                    nomeEpisodio = "Estreia da Série".t(),
                                    dataExibicaoStr = dataEstreia,
                                    dataExibicaoMillis = millisEstreia,
                                    idTmdb = serie.idTmdb,
                                    tipoItem = "SERIE"
                                )
                            } else {
                                null
                            }
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }

            listaTemporaria.addAll(resultadosSeries)

            // 2. Processa Filmes em "Quero Assistir" / "Descobrir" com data de lançamento futura ou recente
            val filmesPlanejados = listaDeMidias.filter { midia ->
                midia.tipo.equals("Filme", ignoreCase = true) &&
                    midia.obterStatusEnum() != StatusMidia.CONCLUIDO &&
                    midia.dataLancamento.isNotBlank() &&
                    midia.idTmdb > 0
            }.distinctBy { it.idTmdb }

            for (filme in filmesPlanejados) {
                val millis = parseDataMillisSeguro(filme.dataLancamento)
                // Inclui se a data for futura ou dos últimos 30 dias
                if (millis >= (hojeMillis - 2592000000L)) {
                    listaTemporaria.add(
                        ItemCalendario(
                            serieTitulo = filme.titulo,
                            capaUrl = filme.imagemCapa,
                            numeroTemporada = 0,
                            numeroEpisodio = 0,
                            nomeEpisodio = "Estreia Oficial nos Cinemas / Streaming",
                            dataExibicaoStr = filme.dataLancamento,
                            dataExibicaoMillis = millis,
                            idTmdb = filme.idTmdb,
                            tipoItem = "FILME"
                        )
                    )
                }
            }
        }

        itensCalendario = listaTemporaria.sortedBy { it.dataExibicaoMillis }
        carregando = false
    }

    val hojeAgoraMillis = remember { System.currentTimeMillis() }
    val umaSemanaFrenteMillis = remember(hojeAgoraMillis) { hojeAgoraMillis + (7L * 24 * 60 * 60 * 1000) }
    val umDiaAtrasMillis = remember(hojeAgoraMillis) { hojeAgoraMillis - (24L * 60 * 60 * 1000) }

    val itensEstaSemana = remember(itensCalendario) {
        itensCalendario.filter { it.dataExibicaoMillis in umDiaAtrasMillis..umaSemanaFrenteMillis }
    }

    val itensFiltrados = remember(itensCalendario, filtroSelecionado) {
        when (filtroSelecionado) {
            "ESTA_SEMANA" -> itensEstaSemana
            "SERIE" -> itensCalendario.filter { it.tipoItem == "SERIE" }
            "FILME" -> itensCalendario.filter { it.tipoItem == "FILME" }
            else -> itensCalendario
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agenda do Cinéfilo".t(), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar".t())
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                    navigationIconContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Chips de Filtro
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filtroSelecionado == "TODOS",
                    onClick = { filtroSelecionado = "TODOS" },
                    label = { Text("${"Todos".t()} (${itensCalendario.size})") }
                )
                FilterChip(
                    selected = filtroSelecionado == "ESTA_SEMANA",
                    onClick = { filtroSelecionado = "ESTA_SEMANA" },
                    label = { Text("⚡ " + "Esta Semana".t() + " (${itensEstaSemana.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                FilterChip(
                    selected = filtroSelecionado == "SERIE",
                    onClick = { filtroSelecionado = "SERIE" },
                    label = { Text("📺 Séries".t()) }
                )
                FilterChip(
                    selected = filtroSelecionado == "FILME",
                    onClick = { filtroSelecionado = "FILME" },
                    label = { Text("🎬 Filmes".t()) }
                )
            }

            if (filtroSelecionado != "ESTA_SEMANA" && itensEstaSemana.isNotEmpty() && !carregando) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { filtroSelecionado = "ESTA_SEMANA" },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "🗓️", fontSize = 20.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No Ar Esta Semana".t(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${itensEstaSemana.size} ${"lançamentos previstos para os próximos 7 dias!".t()}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (carregando) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (itensFiltrados.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Nenhum lançamento futuro encontrado para as mídias da sua lista.".t(),
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(itensFiltrados) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onMidiaClique(item.idTmdb, if (item.tipoItem == "FILME") "Filme" else "Série") },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.capaUrl.isNotBlank()) {
                                        SubcomposeAsyncImage(
                                            model = item.capaUrl,
                                            contentDescription = item.serieTitulo,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (item.tipoItem == "FILME") Icons.Default.Movie else Icons.Default.Tv,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = MidiaLocalizationManager.obterTituloLocalizadoPorId(item.idTmdb, item.serieTitulo),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    if (item.tipoItem == "SERIE") {
                                        Text(
                                            text = formatarTemporadaEpisodio(item.numeroTemporada, item.numeroEpisodio),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Text(
                                            text = "🎬 Lançamento de Filme".t(),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFFF59E0B)
                                        )
                                    }
                                    if (!item.nomeEpisodio.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "\"${item.nomeEpisodio}\"",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${"📅 Data:".t()} ${item.dataExibicaoStr}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                // Botão Adicionar ao Calendário do Sistema
                                IconButton(
                                    onClick = {
                                        adicionarAoGoogleAgenda(contexto, item)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Event,
                                        contentDescription = "Agendar Lembrete".t(),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dispara uma Intent nativa para adicionar o evento ao Google Calendar / Calendário padrão do Android.
 */
private fun adicionarAoGoogleAgenda(context: Context, item: ItemCalendario) {
    try {
        val tituloLocalizado = MidiaLocalizationManager.obterTituloLocalizadoPorId(item.idTmdb, item.serieTitulo)
        val tituloEvento = if (item.tipoItem == "SERIE") {
            "${"Lançamento".t()}: $tituloLocalizado (${formatarTemporadaEpisodio(item.numeroTemporada, item.numeroEpisodio)})"
        } else {
            "${"Estreia do Filme".t()}: $tituloLocalizado"
        }

        val descricao = item.nomeEpisodio ?: "Lembrete sincronizado pelo CineList".t()

        val dataMillis = if (item.dataExibicaoMillis > 0) item.dataExibicaoMillis else System.currentTimeMillis()

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, tituloEvento)
            putExtra(CalendarContract.Events.DESCRIPTION, descricao)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, dataMillis + 20 * 3600 * 1000L) // 20:00 do dia
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, dataMillis + 22 * 3600 * 1000L) // 22:00
            putExtra(CalendarContract.Events.ALL_DAY, true)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Não foi possível abrir o aplicativo de calendário.".t(), Toast.LENGTH_SHORT).show()
    }
}
