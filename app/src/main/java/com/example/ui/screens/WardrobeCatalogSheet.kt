package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.WardrobeCategory
import com.example.model.WardrobeItem
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet

@Composable
fun WardrobeCatalogSection(
    wardrobeItems: List<WardrobeItem>,
    activeOutfitId: String,
    language: AppLanguage,
    isDressingInProgress: Boolean,
    onWearStepByStep: (WardrobeItem) -> Unit,
    onImportLocalGlb: (Uri, String, WardrobeCategory) -> Unit,
    onPublishCommunityOutfit: (String, WardrobeCategory, String, String, String) -> Unit,
    onDeleteOutfit: (WardrobeItem) -> Unit
) {
    val strings = LocalMayaStrings.current
    var selectedCategory by remember { mutableStateOf(WardrobeCategory.ALL) }
    var showWhereToPutFiles by remember { mutableStateOf(false) }
    var showPublishDialog by remember { mutableStateOf(false) }
    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    var importNameInput by remember { mutableStateOf("") }
    var importCategory by remember { mutableStateOf(WardrobeCategory.SAREE) }

    val glbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingPickedUri = uri
            importNameInput = ""
        }
    }

    val filteredItems = remember(wardrobeItems, selectedCategory) {
        if (selectedCategory == WardrobeCategory.ALL) wardrobeItems
        else wardrobeItems.filter { it.category == selectedCategory }
    }

    MayaGlowCard(accentColor = MayaRose) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Checkroom, contentDescription = null, tint = MayaRose)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.wardrobeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = { showWhereToPutFiles = !showWhereToPutFiles },
                    modifier = Modifier.testTag("wardrobe_file_help_button")
                ) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = strings.whereToPutFilesTitle)
                }
            }

            if (showWhereToPutFiles) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.whereToPutFilesTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "১) সহজ উপায় (ফোনের ভেতরে): নিচের '.glb / .vrm ফাইল যোগ করুন' বাটনে ট্যাপ করে আপনার ফোনের Downloads থেকে ফাইল সিলেক্ট করুন — অ্যাপ সরাসরি সেটি অটো-সেভ করবে।\n২) প্রজেক্ট ফোল্ডারে (ডেভেলপার): কোডের `app/src/main/assets/avatars/` ফোল্ডারে `.glb` বা `.vrm` রাখলে অ্যাপ চালুর সাথে সাথেই অটো দেখা যাবে।\n৩) সবার জন্য শেয়ার: নিচের ক্লাউড বাটনে `.glb` লিংক দিলে সোশ্যাল মিডিয়ার সব ক্রিয়েটর ব্যবহার করতে পারবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Action Buttons: Import local .glb/.vrm + Share Community Cloud Outfit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { glbPickerLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wardrobe_import_glb_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.import3dFileAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = { showPublishDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wardrobe_publish_cloud_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareOutfitCloudAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WardrobeCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.localizedLabel(language)) },
                        modifier = Modifier.testTag("wardrobe_cat_${cat.id}")
                    )
                }
            }

            // Outfit Cards List
            filteredItems.forEach { item ->
                val isSelected = item.id == activeOutfitId
                val swatchColor = remember(item.accentHex) {
                    runCatching { Color(android.graphics.Color.parseColor(item.accentHex)) }.getOrElse { MayaViolet }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected) 1.5.dp else 0.dp,
                            color = if (isSelected) MayaRose else Color.Transparent,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("wardrobe_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Checkroom,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.category.localizedLabel(language)} · ${item.creatorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.isLocalFile || item.isCommunityShared) {
                            IconButton(onClick = { onDeleteOutfit(item) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete)
                            }
                        }
                        OutlinedButton(
                            onClick = { onWearStepByStep(item) },
                            enabled = !isDressingInProgress,
                            modifier = Modifier.testTag("wear_outfit_btn_${item.id}")
                        ) {
                            Text(
                                text = if (isSelected) "আবার পরো" else "ধাপে ধাপে পরো",
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog 1: Name & categorize picked .glb/.vrm file
    if (pendingPickedUri != null) {
        ImportGlbOutfitDialog(
            language = language,
            initialName = importNameInput,
            initialCategory = importCategory,
            onDismiss = { pendingPickedUri = null },
            onConfirm = { finalName, finalCat ->
                val u = pendingPickedUri
                pendingPickedUri = null
                if (u != null) {
                    onImportLocalGlb(u, finalName, finalCat)
                }
            }
        )
    }

    // Dialog 2: Publish a community .glb outfit URL for all creators in Firestore
    if (showPublishDialog) {
        var outfitName by remember { mutableStateOf("") }
        var outfitDesc by remember { mutableStateOf("") }
        var outfitUrl by remember { mutableStateOf("") }
        var outfitCat by remember { mutableStateOf(WardrobeCategory.SAREE) }

        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text(strings.shareOutfitCloudAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "আপনার .glb ফাইল লিংক এখানে দিলে সব ইউটিউব ক্রিয়েটর এই ওয়ার্ডরোব পোশাকটি ধাপে ধাপে ব্যবহার করতে পারবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = outfitName,
                        onValueChange = { outfitName = it },
                        label = { Text("পোশাকের নাম (যেমন: নীলাম্বরী শাড়ি)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = outfitUrl,
                        onValueChange = { outfitUrl = it },
                        label = { Text(".glb / .vrm মডেল HTTPS URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = outfitDesc,
                        onValueChange = { outfitDesc = it },
                        label = { Text("বিবরণ") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            WardrobeCategory.SAREE,
                            WardrobeCategory.KURTI,
                            WardrobeCategory.LEHENGA,
                            WardrobeCategory.CASUAL,
                            WardrobeCategory.EVENING,
                            WardrobeCategory.WESTERN
                        ).forEach { cat ->
                            FilterChip(
                                selected = outfitCat == cat,
                                onClick = { outfitCat = cat },
                                label = { Text(cat.localizedLabel(language)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPublishCommunityOutfit(outfitName, outfitCat, outfitDesc, outfitUrl, "")
                        showPublishDialog = false
                    },
                    enabled = outfitName.isNotBlank() && outfitUrl.startsWith("http")
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublishDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun ImportGlbOutfitDialog(
    language: AppLanguage,
    initialName: String = "",
    initialCategory: WardrobeCategory = WardrobeCategory.SAREE,
    onDismiss: () -> Unit,
    onConfirm: (String, WardrobeCategory) -> Unit
) {
    val strings = LocalMayaStrings.current
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (language) {
                    AppLanguage.BANGLA -> "৩ডি ফাইল / পোশাকের নাম দিন"
                    AppLanguage.HINDI -> "3D फ़ाइल / ड्रेस का नाम दें"
                    AppLanguage.ENGLISH -> "Name 3D Model / Outfit"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("নাম (যেমন: গোল্ডেন শাড়ি / মায়া ৩ডি)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("import_glb_name_input")
                )
                Text("ক্যাটাগরি:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        WardrobeCategory.SAREE,
                        WardrobeCategory.KURTI,
                        WardrobeCategory.LEHENGA,
                        WardrobeCategory.CASUAL,
                        WardrobeCategory.EVENING,
                        WardrobeCategory.CUSTOM
                    ).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.localizedLabel(language)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput, category) },
                modifier = Modifier.testTag("import_glb_confirm_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
