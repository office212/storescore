package com.storescore.app.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storescore.app.BuildConfig
import com.storescore.app.R
import com.storescore.app.core.*
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalClock
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalInstruments
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.LocalLight
import com.storescore.app.ui.theme.Shape
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverArt
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.Certificates
import com.storescore.engine.session.MusicNames
import java.time.LocalDate

val ExportTarget.title: String get() = when (this) { is ExportTarget.Piece -> title; is ExportTarget.Session -> name }

/** A piece has its own picture; a playlist or a day is shown in the light of the page it was opened from. */
@Composable
private fun ExportTarget.cover(): CoverKey {
    val here = LocalLight.current
    return if (this is ExportTarget.Piece && catalogReady()) CoverKey(styleCover(request.styleId).category, request.seed) else CoverKey(here, title)
}

/** What is being saved, as a record in its sleeve. */
@Composable
private fun Sleeve(target: ExportTarget) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.lg), Alignment.CenterVertically) {
    CoverArt(target.cover(), Modifier.size(112.dp), Shape.medium)
    Text(target.title, Modifier.weight(1f), style = StoreTheme.type.headline, color = StoreTheme.colors.ink)
}

/** Hands finished files to another app: mail, messages, a drive. */
fun share(context: Context, files: List<ExportedFile>) {
    val uris = ArrayList(files.map { it.uri.toUri() })
    val mime = files.map { it.mime }.distinct().singleOrNull() ?: "*/*"
    val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType(mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (uris.size == 1) send.putExtra(Intent.EXTRA_STREAM, uris[0]) else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    context.startActivity(Intent.createChooser(send, null))
}

@Composable
fun ExportSheet(target: ExportTarget, onDismiss: () -> Unit) = StoreSheet(str(R.string.save_file), onDismiss) { ExportPanel(target, onDismiss) }

@Composable
internal fun ColumnScope.ExportPanel(target: ExportTarget, onDismiss: () -> Unit) {
    val exporter = LocalGraph.current.exporter
    val state by exporter.state.collectAsStateWithLifecycle()
    val c = StoreTheme.colors; val context = LocalContext.current
    var wav by rememberSaveable { mutableStateOf(false) }
    var paper by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(horizontal = Space.lg), Arrangement.spacedBy(Space.md)) {
        when (val s = state) {
            ExportState.Idle -> {
                Sleeve(target)
                RowGroup(Modifier.selectableGroup(), c.background) {
                    ChoiceRow(str(R.string.format_mp3), !wav, { wav = false }, subtitle = str(R.string.format_mp3_text))
                    Seam()
                    ChoiceRow(str(R.string.format_wav), wav, { wav = true }, subtitle = str(R.string.format_wav_text))
                    Seam()
                    SwitchRow(str(R.string.with_certificate), paper, { paper = it }, subtitle = str(R.string.with_certificate_text))
                }
                Statement()
                StoreButton(str(R.string.save_file_now), { exporter.export(target, if (wav) ExportFormat.WAV else ExportFormat.MP3, paper) }, Modifier.fillMaxWidth(), icon = StoreIcons.Export)
                StoreButton(str(R.string.only_certificate), { exporter.certificate(target) }, Modifier.fillMaxWidth(), ButtonStyle.Quiet, StoreIcons.Certificate)
            }
            is ExportState.Running -> {
                Sleeve(s.target)
                Meter(s.progress)
                Text(str(R.string.export_running, (s.progress * 100).toInt()), style = StoreTheme.type.body, color = c.inkMuted)
                StoreButton(str(R.string.export_background), onDismiss, Modifier.fillMaxWidth(), ButtonStyle.Secondary)
                StoreButton(str(R.string.export_cancel), exporter::cancel, Modifier.fillMaxWidth(), ButtonStyle.Quiet)
            }
            is ExportState.Done -> {
                Sleeve(s.target)
                Fact(StoreIcons.Check, str(R.string.export_done), tint = c.success)
                RowGroup(fill = c.background) {
                    s.files.forEachIndexed { i, f ->
                        if (i > 0) Seam()
                        SettingsRow(f.name, icon = if (f.mime == "application/pdf") StoreIcons.Certificate else StoreIcons.Audition)
                    }
                }
                Statement()
                StoreButton(str(R.string.share), { share(context, s.files) }, Modifier.fillMaxWidth(), icon = StoreIcons.Share)
                StoreButton(str(R.string.done), { exporter.dismiss(); onDismiss() }, Modifier.fillMaxWidth(), ButtonStyle.Quiet)
            }
            is ExportState.Failed -> {
                Banner(str(R.string.export_failed), kind = BannerKind.Warning, text = str(if (s.noSpace) R.string.export_no_space else R.string.export_failed_text))
                StoreButton(str(R.string.try_again), exporter::dismiss, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The promise, said wherever music leaves the app. */
@Composable
fun Statement(modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.md), Alignment.CenterVertically) {
    Icon(StoreIcons.Certificate, null, Modifier.size(24.dp), tint = StoreTheme.colors.accent)
    Text(str(R.string.yours_to_use), style = StoreTheme.type.titleSmall, color = StoreTheme.colors.ink)
}

@Composable
private fun Meter(progress: Float) {
    val c = StoreTheme.colors; val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.fillMaxWidth().height(8.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }.drawBehind {
        val r = CornerRadius(size.height / 2); val w = size.width * progress.coerceIn(0f, 1f)
        drawRoundRect(c.seam, cornerRadius = r)
        drawRoundRect(c.metal, Offset(if (rtl) size.width - w else 0f, 0f), size.copy(width = w), r)
    })
}

private class CatalogNames(val bank: InstrumentBank, val recipes: com.storescore.engine.recipe.Recipes) : MusicNames {
    override fun style(styleId: String) = Styles.find(styleId)?.name ?: L10n(styleId, styleId)
    override fun instruments(request: PieceRequest) = (if (request.recipe != null) recipes.players(request) else Styles.find(request.styleId)?.instruments?.map { (role, id) -> request.mixer.of(role).instrumentId ?: id }).orEmpty().distinct().filter(bank::has).map { bank.info(it).name }
}

/** What the owner may do with the music, in plain words, with the certificate of what is playing as the example. */
@Composable
fun CertificatesScreen() {
    val nav = LocalNav.current; val c = StoreTheme.colors; val he = isHebrew()
    val bank = LocalInstruments.current; val clock = LocalClock.current
    val recipes = com.storescore.app.ui.nav.LocalGraph.current.studio.recipes
    val now by player { it.now?.let { n -> n.request to n.title } }
    val business by library { it.settings.businessName }
    Page(str(R.string.certificates)) {
        if (!catalogReady()) return@Page
        val request = now?.first ?: remember { PieceRequest(Presets.beginner[0].styles[0].styleId, 1, 240) }
        val text = remember(request, business, he) { Certificates(CatalogNames(bank, recipes), BuildConfig.VERSION_NAME).forPiece(request, now?.second?.get(he), business, LocalDate.now(clock)).text(he) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm).column(), Arrangement.spacedBy(Space.lg)) {
            Text(str(R.string.yours_to_use), Modifier.semantics { heading() }, style = StoreTheme.type.headline, color = c.ink)
            Text(str(R.string.certificates_text), style = StoreTheme.type.body, color = c.ink)
            CertificateCard(
                text.heading, text.terms[0],
                (if (now != null) listOf(CertificateLine(text.columns[1], text.rows[0].title)) + text.fields.filter { it.value != "StoreScore ${BuildConfig.VERSION_NAME}" }.map { CertificateLine(it.label, if (it.value.startsWith("SS-")) ltr(it.value) else it.value) }
                else listOf(CertificateLine(text.columns[1], str(R.string.certificate_example)))),
                styleCover(request.styleId),
            )
            now?.let { n -> StoreButton(str(R.string.get_certificate), { nav.export(ExportTarget.Piece(n.first, n.second.get(he))) }, Modifier.fillMaxWidth(), icon = StoreIcons.Certificate) }
            Text(text.termsHeading, Modifier.semantics { heading() }, style = StoreTheme.type.title, color = c.ink)
            for (t in text.terms.drop(1)) Text(t, style = StoreTheme.type.body, color = c.ink)
            Text(text.verification, Modifier.padding(bottom = Space.lg), style = StoreTheme.type.bodySmall, color = c.inkMuted)
        }
    }
}
