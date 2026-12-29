package com.stencilla.app.ui.closet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.MannequinRepository
import com.stencilla.app.data.local.db.title
import com.stencilla.app.data.repository.details
import com.stencilla.app.data.repository.goesOnMannequin
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.ColorDot
import com.stencilla.app.ui.components.ExpandableRow
import com.stencilla.app.ui.components.Field
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.components.Stat
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.components.mainShade
import com.stencilla.app.ui.components.shade
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.util.ImageFileUtil
import androidx.compose.ui.text.style.TextAlign
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** One piece of clothing: what the AI read from the photo, and the few things only the owner knows. */
@Composable
fun ItemDetailScreen(onBack: () -> Unit, onAddPhoto: (String) -> Unit, viewModel: ItemDetailViewModel = hiltViewModel()) {
    val loaded by viewModel.item.collectAsState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(SColors.ProfileBg).statusBarsPadding()) {
        val item = loaded
        SubPageHeader(item?.title ?: "", onBack) {
            if (item != null) IconButton(onClick = { viewModel.edit { copy(isFavorite = !isFavorite) } }) {
                Icon(
                    if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (item.isFavorite) "Remove from favourites" else "Add to favourites", tint = SColors.ProfileBrand,
                )
            }
        }
        if (item != null) Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Picture(item, viewModel) { onAddPhoto(item.id) }
            Stats(item)
            Check(item, viewModel)
            Tags(item, viewModel::editTags)
            Details(item, viewModel)
            OwnerDetails(item, viewModel::edit)
            // Changes are kept as they are made. This confirms them, redraws a corrected piece and closes the page.
            InkButton("Save", { viewModel.save(); onBack() }, Modifier.fillMaxWidth())
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Remove from closet", fontSize = 13.sp, color = SColors.Error)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Remove this piece?") },
        text = { Text("Its photo and details are deleted from this phone. This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete(onBack) }) { Text("Remove", color = SColors.Error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it", color = SColors.BrandDark) } },
    )
}

/** Clothes on the mannequin, with a way to draw them anew. Accessories cut out or as photographed. */
@Composable
private fun Picture(item: ClothingItemEntity, viewModel: ItemDetailViewModel, onAddPhoto: () -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    val path = item.localImagePath
    val drawing by viewModel.drawing.collectAsState()
    val next = remember(path, item.category) { viewModel.nextPhoto(item)?.path }
    val drawn = remember(path, drawing) { File(ImageFileUtil.originalPath(path) + ImageFileUtil.WORN).exists() }
    val lost = remember(path) { !File(ImageFileUtil.originalPath(path)).exists() }
    val failed = (drawing.failures[item.id] ?: 0) >= MannequinRepository.MAX_FAILURES
    AsyncImage(
        model = File(path), contentDescription = item.title, contentScale = ContentScale.Fit,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(if (path.endsWith(ImageFileUtil.WORN)) 3f / 4f else 1f).clip(SShapes.Sheet).background(SColors.PhotoBg)
            .padding(if (path.endsWith(ImageFileUtil.CUT)) 16.dp else 0.dp),
    )
    if (lost || item.goesOnMannequin && !drawn) Text(
        when {
            lost -> "The photo of this piece is not on this phone."
            failed -> "The mannequin picture did not work out."
            drawing.usedUp -> "No pictures left for now. This piece is drawn on the mannequin later."
            else -> "Drawing it on the mannequin…"
        },
        Modifier.padding(top = 10.dp), fontSize = 13.sp, color = SColors.G3, textAlign = TextAlign.Center,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (lost) TextButton(onAddPhoto) { Text("Add its photo", fontSize = 13.sp, color = SColors.BrandDark) }
        if (next != null) TextButton({ viewModel.switchPhoto(item) }) {
            Text(if (next.endsWith(ImageFileUtil.CUT)) "Show the cut-out" else "Show the photo", fontSize = 13.sp, color = SColors.BrandDark)
        }
        if (item.goesOnMannequin && !lost && (drawn || failed)) TextButton({ viewModel.drawAgain(item) }) { Text("Draw again", fontSize = 13.sp, color = SColors.BrandDark) }
    }
}

/** Asks whether the AI read a new piece correctly. If not, now or later, its photo on this phone is read again. */
@Composable
private fun Check(item: ClothingItemEntity, viewModel: ItemDetailViewModel) {
    val reading by viewModel.reading.collectAsState()
    var wrong by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    val photo = remember(item.localImagePath) { File(ImageFileUtil.originalPath(item.localImagePath)).takeIf { it.exists() } }
    if (!wrong && !item.needsClarification) {
        if (photo != null) TextButton({ wrong = true }, Modifier.fillMaxWidth()) { Text("The AI read it wrong", fontSize = 13.sp, color = SColors.BrandDark) }
        return
    }
    FormCard {
        Heading(if (wrong) "What is wrong?" else "Did the AI read it right?")
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (photo != null) AsyncImage(
                model = photo, contentDescription = "Your photo", contentScale = ContentScale.Fit,
                modifier = Modifier.width(84.dp).height(104.dp).clip(SShapes.Sheet).background(SColors.PhotoBg),
            )
            Text(
                if (wrong) "Your photo is read again. All details below are replaced" + (if (item.goesOnMannequin) " and a new mannequin picture is drawn." else ".")
                else item.clarificationQuestion ?: "Compare your photo with the details below.",
                fontSize = 13.sp, color = SColors.G2,
            )
        }
        if (wrong) Field("For example: it is a dress, not a top (optional)", note, { note = it.take(300) }, lines = 2)
        reading.error?.let { Text(it, fontSize = 12.sp, color = SColors.Error) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (wrong) {
                InkButton("Cancel", { wrong = false }, Modifier.weight(1f), enabled = !reading.busy, outlined = true)
                InkButton(if (reading.busy) "Reading…" else "Read again", { viewModel.readAgain(note) { wrong = false; note = "" } }, Modifier.weight(1f), enabled = !reading.busy)
            } else {
                if (photo != null) InkButton("It's wrong", { wrong = true }, Modifier.weight(1f), outlined = true)
                InkButton("Looks right", { viewModel.editTags { this } }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stats(item: ClothingItemEntity) {
    val price = item.purchasePriceCents
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Worn", if (item.wearCount == 1) "1 time" else "${item.wearCount} times", Modifier.weight(1f))
        Stat("Last worn", item.lastWornAt?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) } ?: "Not yet", Modifier.weight(1f))
        Stat("Cost per wear", if (price != null && item.wearCount > 0) "%.2f".format(price / 100.0 / item.wearCount) else "–", Modifier.weight(1f))
    }
}

@Composable
private fun Tags(item: ClothingItemEntity, edit: (ClothingItemEntity.() -> ClothingItemEntity) -> Unit) = FormCard {
    Heading("Filled in by the AI")
    Text("Tap a line to correct it.", fontSize = 12.sp, color = SColors.G3)
    val fits = StyleOptions.itemFits(item.category)
    ChoiceRow("Category", StyleOptions.itemCategories, item.category) { v ->
        // A piece always keeps a category, and only a fit that exists for it.
        if (v != null) edit { copy(category = v, fit = fit?.takeIf { f -> StyleOptions.itemFits(v).any { it.value == f } }) }
    }
    ExpandableRow("Type", { Value(item.subcategory?.replace('_', ' ')?.replaceFirstChar { it.uppercase() }) }) {
        val types = StyleOptions.itemTypes(item.category)
        if (types.isNotEmpty()) Chips("", types, item.subcategory?.replace('_', ' ')?.lowercase()) { v -> edit { copy(subcategory = v) } }
        Field(if (types.isEmpty()) "For example t-shirt, saree or sneakers" else "Or type another one", item.subcategory.orEmpty(), { v -> edit { copy(subcategory = v.take(60).ifBlank { null }) } })
    }
    // A colour picked by name replaces the shade read from the photo.
    ChoiceRow("Main colour", StyleOptions.colors, item.colorPrimary, item.mainShade) { v -> edit { copy(colorPrimary = v, colorPrimaryHex = null) } }
    ChoiceRow("Second colour", StyleOptions.colors, item.colorSecondary, shade(item.colorSecondaryHex, item.colorSecondary)) { v ->
        edit { copy(colorSecondary = v, colorSecondaryHex = null) }
    }
    ChoiceRow("Pattern", StyleOptions.patterns, item.pattern) { v -> edit { copy(pattern = v) } }
    ChoiceRow("Material", StyleOptions.materials, item.material) { v -> edit { copy(material = v) } }
    if (fits.isNotEmpty()) ChoiceRow(if (item.category == "bottom") "Cut" else "Fit", fits, item.fit) { v -> edit { copy(fit = v) } }
    ChoiceRow("Formality", StyleOptions.itemFormalities, item.formality) { v -> edit { copy(formality = v) } }
    ChoiceRow("Season", StyleOptions.itemSeasons, item.season) { v -> edit { copy(season = v) } }
}

/** Everything else the AI saw, such as collar, buttons and stitching. The mannequin picture is drawn from these lines. */
@Composable
private fun Details(item: ClothingItemEntity, viewModel: ItemDetailViewModel) = FormCard {
    val reading by viewModel.reading.collectAsState()
    val details = item.details().toMap()
    val options = StyleOptions.itemDetails(item.category).toMap()
    Heading("Details from the photo")
    if (details.isEmpty()) {
        Text(item.aiImageDescription ?: "No details yet.", fontSize = 13.sp, color = SColors.G2)
        TextButton(viewModel::readDetails, enabled = !reading.busy) {
            Text(if (reading.busy) "Looking at the photo…" else "Read every detail from the photo", fontSize = 13.sp, color = SColors.BrandDark)
        }
        reading.error?.let { Text(it, fontSize = 12.sp, color = SColors.Error) }
    }
    // The one sentence that older pieces have would be lost by adding a detail: those are read again first.
    if (details.isNotEmpty() || item.aiImageDescription == null && options.isNotEmpty()) {
        Text(
            if (item.goesOnMannequin) "Tap a line to correct it. When you save, the mannequin picture is drawn again with your corrections." else "Tap a line to correct it.",
            fontSize = 12.sp, color = SColors.G3,
        )
        (details.keys - options.keys + options.keys).forEach { label ->
            key(label) {
                val value = details[label].orEmpty()
                ExpandableRow(if (label == "Neckline") "Collar or neckline" else label, { Value(value.replaceFirstChar { it.uppercase() }.ifBlank { null }) }) {
                    options[label]?.let { Chips("", it, value.lowercase()) { v -> viewModel.editDetail(label, if (v == value.lowercase()) "" else v) } }
                    Field(if (label in options) "Or describe it yourself" else "What it looks like", value, { v -> viewModel.editDetail(label, v) }, lines = 2)
                }
            }
        }
    }
}

@Composable
private fun OwnerDetails(item: ClothingItemEntity, edit: (ClothingItemEntity.() -> ClothingItemEntity) -> Unit) {
    var price by rememberSaveable(item.id) { mutableStateOf(item.purchasePriceCents?.let { "%.2f".format(java.util.Locale.ROOT, it / 100.0).removeSuffix(".00") } ?: "") }
    val amount = price.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..9_999_999.0 }
    FormCard {
        Heading("Only you know these")
        Text("All optional.", fontSize = 12.sp, color = SColors.G3)
        Field("Brand", item.brand.orEmpty(), { v -> edit { copy(brand = v.take(60).ifBlank { null }) } })
        Field("Size", item.size.orEmpty(), { v -> edit { copy(size = v.take(20).ifBlank { null }) } })
        Field(
            "Price you paid", price,
            { v ->
                price = v
                val typed = v.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..9_999_999.0 }
                edit { copy(purchasePriceCents = typed?.let { (it * 100).roundToInt() }) }
            },
            decimal = true, error = if (price.isNotBlank() && amount == null) "Use a number, such as 1299" else null,
        )
    }
    FormCard {
        Heading("Can you wear it now?")
        ChoiceRow("Laundry", StyleOptions.laundryStates, item.laundryState) { v -> if (v != null) edit { copy(laundryState = v) } }
        ChoiceRow("Availability", StyleOptions.availabilities, item.availability) { v -> if (v != null) edit { copy(availability = v) } }
        ChoiceRow("Condition", StyleOptions.conditions, item.condition) { v -> if (v != null) edit { copy(condition = v) } }
        if (item.condition == "needs_repair" || item.repairNote != null) {
            Field("What needs fixing?", item.repairNote.orEmpty(), { v -> edit { copy(repairNote = v.take(300).ifBlank { null }) } }, lines = 2)
        }
    }
}

/** Shows the current choice; the options appear on tap. Tapping the chosen option again gives null. */
@Composable
private fun ChoiceRow(label: String, options: List<ChipOption>, selected: String?, color: Color? = null, onSelect: (String?) -> Unit) {
    val shown = options.firstOrNull { it.value == selected }?.label ?: selected?.replace('_', ' ')?.replaceFirstChar { it.uppercase() }
    ExpandableRow(label, { Value(shown, color) }) { Chips("", options, selected) { v -> onSelect(v.takeIf { it != selected }) } }
}

@Composable
private fun Value(text: String?, color: Color? = null) {
    color?.let { ColorDot(it, 16.dp) }
    Text(
        text ?: "Add", Modifier.widthIn(max = 210.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium,
        color = if (text == null) SColors.BrandDark else SColors.G1, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
