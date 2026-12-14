package com.example.data.avatar

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.remote.WardrobeItemDoc
import com.example.model.AppLanguage
import com.example.model.AvatarAction
import com.example.model.AvatarCameraPreset
import com.example.model.DressingStage
import com.example.model.StudioBackdrop
import com.example.model.WardrobeCategory
import com.example.model.WardrobeItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AvatarStudioUiState(
    val activeOutfit: WardrobeItem = AvatarStudioCatalog.starterOutfits.first(),
    val dressingStage: DressingStage = DressingStage(),
    val activeAction: AvatarAction = AvatarAction.IDLE,
    val customPoseJson: String = "",
    val actionTriggerSeq: Long = 0L,
    val backdrop: StudioBackdrop = StudioBackdrop.DARK_STUDIO,
    val cameraPreset: AvatarCameraPreset = AvatarCameraPreset.FULL_BODY,
    val isShowcasePortraitMode: Boolean = false,
    val modelLoadError: String? = null,
    val activeModelSlotLabel: String = ""
)

object AvatarStudioCatalog {
    val starterOutfits: List<WardrobeItem> = listOf(
        WardrobeItem(
            id = "look_casual_lavender",
            name = "ল্যাভেন্ডার ব্লেজার ও আধুনিক ক্যাজুয়াল",
            category = WardrobeCategory.CASUAL,
            description = "আধুনিক ক্রিয়েটর স্টুডিওর জন্য ল্যাভেন্ডার ব্লেজার ও ক্রিম রিবড টপ",
            creatorName = "Maya Default",
            accentHex = "#A78BFA",
            secondaryHex = "#F3E8FF",
            drawableKey = "img_maya_look_casual",
            dressingSteps = listOf(
                "ওয়ার্ডরোব র‍্যাক থেকে আধুনিক ল্যাভেন্ডার ব্লেজার সেট বাছাই করা হচ্ছে",
                "কম্ফোর্ট রিবড টপ ও হাই-ওয়েস্টেড বেস লেয়ার পরা হচ্ছে",
                "মডেস্ট ড্রেসিং পর্দার আড়ালে ব্লেজার ও কলার সেট করা হচ্ছে",
                "সোনালী কানের দুল ও ফাইনাল স্টুডিও পোজ দিয়ে মায়া প্রস্তুত!"
            )
        ),
        WardrobeItem(
            id = "outfit_jamdani_saree",
            name = "রয়্যাল লাল-সোনালী জামদানি শাড়ি",
            category = WardrobeCategory.SAREE,
            description = "বাংলা ও ভারতীয় ঐতিহ্যবাহী উৎসব এবং ইউটিউব ভ্লগের জন্য মার্জিত জামদানি শাড়ি",
            creatorName = "Maya Wardrobe",
            accentHex = "#E11D48",
            secondaryHex = "#FBBF24",
            drawableKey = "img_maya_look_fusion",
            dressingSteps = listOf(
                "ওয়ার্ডরোব থেকে লাল-সোনালী জামদানি শাড়ি ও ম্যাচিং ব্লাউজ বাছাই করা হচ্ছে",
                "মার্জিত ব্লাউজ ও ম্যাচিং শাড়ির বেস স্কার্ট পরা হচ্ছে",
                "ড্রেসিং রুমের পর্দার আড়ালে কুঁচি ও সোনালী আঁচল ভাঁজ করে পিন করা হচ্ছে",
                "চুড়ি, ঝুমকা ও মিষ্টি হাসির সাথে শাড়ি লুক কমপ্লিট!"
            )
        ),
        WardrobeItem(
            id = "outfit_blush_kurti",
            name = "ব্লাশ পিংক ইন্দো-ওয়েস্টার্ন কুর্তি",
            category = WardrobeCategory.KURTI,
            description = "প্রতিদিনের লাইভ চ্যাট ও টিউটোরিয়াল ভিডিওর জন্য আরামদায়ক ব্লাশ-পিংক কুর্তি",
            creatorName = "Maya Default",
            accentHex = "#F472B6",
            secondaryHex = "#FDE68A",
            drawableKey = "img_maya_look_fusion",
            dressingSteps = listOf(
                "ব্লাশ-পিংক এমব্রয়ডারি কুর্তি ও প্লাজো সেট নেওয়া হচ্ছে",
                "স্লিভ ও ম্যাচিং ইনার-টপ বেস সেট করা হচ্ছে",
                "সূক্ষ্ম সোনালী পাড়ের কুর্তি ও হালকা ওড়না সাজানো হচ্ছে",
                "মুক্তার দুল ও ফাইনাল কুর্তি পোজ সম্পন্ন!"
            )
        ),
        WardrobeItem(
            id = "outfit_street_denim",
            name = "স্ট্রিট ডেনিম ও ক্রিম হুডি",
            category = WardrobeCategory.WESTERN,
            description = "টেক রিভিউ, রিঅ্যাকশন ভিডিও ও স্ট্রিট ভ্লগের জন্য স্মার্ট ডেনিম জ্যাকেট",
            creatorName = "Maya Default",
            accentHex = "#38BDF8",
            secondaryHex = "#F8FAFC",
            drawableKey = "img_maya_look_street",
            dressingSteps = listOf(
                "ওয়ার্ডরোব থেকে ক্রপড ডেনিম জ্যাকেট ও ক্রিম হুডি নেওয়া হচ্ছে",
                "নরম ক্রিম হুডি বেস লেয়ার ঠিকমতো পরে নেওয়া হচ্ছে",
                "আধুনিক ডেনিম জ্যাকেট ও স্নিকার স্টাইলিং সেট করা হচ্ছে",
                "ক্লিন হেয়ারস্টাইল ও স্ট্রিট-চিক পোজ প্রস্তুত!"
            )
        ),
        WardrobeItem(
            id = "outfit_emerald_evening",
            name = "এমেরাল্ড টিল ইভনিং গাউন",
            category = WardrobeCategory.EVENING,
            description = "স্পেশাল সেলিব্রেশন ও মিউজিক ভিডিওর জন্য অভিজাত এমেরাল্ড-টিল সাটিন ড্রেস",
            creatorName = "Maya Default",
            accentHex = "#10B981",
            secondaryHex = "#A7F3D0",
            drawableKey = "img_maya_look_evening",
            dressingSteps = listOf(
                "গ্ল্যামার র‍্যাক থেকে এমেরাল্ড-টিল সাটিন গাউন বাছাই করা হচ্ছে",
                "মার্জিত ইনার লাইনিং ও কোমরের ফিট সেট করা হচ্ছে",
                "রেশমি গাউনের ভাঁজ ও শোল্ডার ড্রেপ সাজানো হচ্ছে",
                "সোনালী নেকলেস ও রেড-কার্পেট পোজ দিয়ে মায়া রেডি!"
            )
        ),
        WardrobeItem(
            id = "outfit_royal_lehenga",
            name = "রয়্যাল মেরুন ও মিরর লেহেঙ্গা",
            category = WardrobeCategory.LEHENGA,
            description = "নাচের শর্টস ও ফেস্টিভ ভিডিওর জন্য ঝলমলে লেহেঙ্গা-চোলি সেট",
            creatorName = "Maya Wardrobe",
            accentHex = "#BE185D",
            secondaryHex = "#FCD34D",
            drawableKey = "img_maya_look_fusion",
            dressingSteps = listOf(
                "মেরুন লেহেঙ্গা স্কার্ট, ব্লাউজ ও ওড়না বাছাই করা হচ্ছে",
                "এমব্রয়ডারি করা ব্লাউজ ও বেস স্কার্ট পরা হচ্ছে",
                "ওড়না পিন করে লেহেঙ্গার ফ্লেয়ার ঠিক করা হচ্ছে",
                "মাঙ্গটিকা, চুড়ি ও রয়্যাল ডান্স পোজ রেডি!"
            )
        ),
        WardrobeItem(
            id = "outfit_pastel_saree",
            name = "ল্যাভেন্ডার অর্গানজা মডার্ন শাড়ি",
            category = WardrobeCategory.SAREE,
            description = "কবিতা আবৃত্তি, গল্প বলা ও রোমান্টিক সংলাপ ভিডিওর জন্য প্যাস্টেল অর্গানজা শাড়ি",
            creatorName = "Maya Wardrobe",
            accentHex = "#C084FC",
            secondaryHex = "#F5D0FE",
            drawableKey = "img_maya_look_casual",
            dressingSteps = listOf(
                "প্যাস্টেল অর্গানজা শাড়ি ও পার্ল ব্লাউজ বাছাই করা হচ্ছে",
                "পার্ল-বর্ডার ব্লাউজ ও ইনার স্কার্ট পরা হচ্ছে",
                "ড্রেসিং পর্দার আড়ালে হালকা কুঁচি ও আঁচল সাজানো হচ্ছে",
                "খোঁপায় ফুল ও শান্ত স্নিগ্ধ পোজে মায়া প্রস্তুত!"
            )
        )
    )
}

class AvatarStudioRepository(private val context: Context) {

    private val avatarsDir: File
        get() = File(context.filesDir, "avatars").apply { mkdirs() }

    /**
     * Copies any user-picked .glb or .vrm file from Android SAF (Downloads, Drive, Files)
     * into app-private filesDir/avatars/ without needing storage permissions.
     */
    suspend fun importLocalGlbFile(
        uri: Uri,
        displayName: String?,
        category: WardrobeCategory
    ): Result<WardrobeItem> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveFileName(uri) ?: "maya_avatar_${System.currentTimeMillis()}.glb"
            val ext = rawName.substringAfterLast('.', "glb").lowercase().let {
                if (it == "vrm") "vrm" else "glb"
            }
            val safeSlot = "custom_${System.currentTimeMillis()}.$ext"
            val destFile = File(avatarsDir, safeSlot)

            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Cannot open selected 3D file stream.")

            if (destFile.length() < 128L) {
                destFile.delete()
                error("Selected 3D file is empty or unreadable.")
            }

            val cleanTitle = displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: rawName.substringBeforeLast('.').replace('_', ' ').ifBlank { "Custom 3D Maya" }

            WardrobeItem(
                id = "local_${safeSlot.substringBeforeLast('.')}",
                name = cleanTitle,
                category = category,
                description = "লোকাল ৩ডি ফাইল (${destFile.length() / 1024} KB · .$ext)",
                creatorName = "My Device",
                accentHex = "#38BDF8",
                secondaryHex = "#A78BFA",
                modelUrlOrPath = "local:$safeSlot",
                isLocalFile = true,
                dressingSteps = listOf(
                    "আপনার নিজস্ব ৩ডি মডেল ফাইল ($rawName) প্রস্তুত করা হচ্ছে",
                    "মডেস্ট বেস ও বোন রিগিং ক্যালিব্রেট করা হচ্ছে",
                    "ড্রেসিং রুম পর্দার আড়ালে পোশাক ও টেক্সচার লোড হচ্ছে",
                    "$cleanTitle এখন অ্যাকশন ও লিপ-সিংয়ের জন্য তৈরি!"
                )
            )
        }
    }

    private fun inferCategoryFromFileName(name: String): WardrobeCategory {
        val lower = name.lowercase()
        return when {
            "saree" in lower || "sari" in lower || "shari" in lower || "শাড়ি" in lower || "শাড়ি" in lower -> WardrobeCategory.SAREE
            "kurti" in lower || "salwar" in lower || "কুর্তি" in lower -> WardrobeCategory.KURTI
            "lehenga" in lower || "লেহেঙ্গা" in lower -> WardrobeCategory.LEHENGA
            "gown" in lower || "evening" in lower || "party" in lower -> WardrobeCategory.EVENING
            "denim" in lower || "hoodie" in lower || "western" in lower || "casual" in lower -> WardrobeCategory.WESTERN
            else -> WardrobeCategory.CUSTOM
        }
    }

    /**
     * Scans both app-private filesDir/avatars/ AND bundled assets/avatars/
     * so any .glb/.vrm placed by the user or developer appears automatically!
     */
    suspend fun loadLocalAndBundledItems(): List<WardrobeItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<WardrobeItem>()

        // 1. Scan bundled assets/avatars/
        runCatching {
            context.assets.list("avatars")?.forEach { name ->
                if (name.endsWith(".glb", true) || name.endsWith(".vrm", true)) {
                    val pretty = name.substringBeforeLast('.').replace('_', ' ')
                    result += WardrobeItem(
                        id = "asset_$name",
                        name = "$pretty (অ্যাপ ৩ডি)",
                        category = inferCategoryFromFileName(name),
                        description = "অ্যাপের assets/avatars ফোল্ডার থেকে লোড করা রিয়েলিস্টিক ৩ডি ক্যারেক্টার",
                        creatorName = "App Bundle",
                        accentHex = "#22D3EE",
                        secondaryHex = "#818CF8",
                        modelUrlOrPath = "asset:$name",
                        isLocalFile = false
                    )
                }
            }
        }

        // 2. Scan imported local filesDir/avatars/
        runCatching {
            avatarsDir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".glb", true) || it.name.endsWith(".vrm", true)) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { file ->
                    val pretty = file.name.substringBeforeLast('.').replace('_', ' ')
                    result += WardrobeItem(
                        id = "local_${file.name.substringBeforeLast('.')}",
                        name = pretty,
                        category = inferCategoryFromFileName(file.name),
                        description = "ফোন থেকে ইমপোর্ট করা ৩ডি ফাইল (${file.length() / 1024} KB)",
                        creatorName = "My Device",
                        accentHex = "#38BDF8",
                        secondaryHex = "#C084FC",
                        modelUrlOrPath = "local:${file.name}",
                        isLocalFile = true
                    )
                }
        }

        result
    }

    fun resolveServeFile(requestPath: String): Pair<java.io.InputStream, String>? {
        val clean = requestPath.trimStart('/')
        return when {
            clean.startsWith("models/") -> {
                val fileName = clean.removePrefix("models/").substringBefore('?')
                if (fileName.contains("..")) return null
                val target = File(avatarsDir, fileName)
                if (target.exists() && target.isFile) {
                    target.inputStream() to "model/gltf-binary"
                } else null
            }
            clean.startsWith("assets_models/") -> {
                val fileName = clean.removePrefix("assets_models/").substringBefore('?')
                if (fileName.contains("..")) return null
                runCatching {
                    context.assets.open("avatars/$fileName") to "model/gltf-binary"
                }.getOrNull()
            }
            else -> null
        }
    }

    suspend fun deleteLocalItem(item: WardrobeItem): Boolean = withContext(Dispatchers.IO) {
        if (!item.modelUrlOrPath.startsWith("local:")) return@withContext false
        val fileName = item.modelUrlOrPath.removePrefix("local:")
        val target = File(avatarsDir, fileName)
        !target.exists() || target.delete()
    }

    fun mapCloudDocs(docs: List<WardrobeItemDoc>): List<WardrobeItem> = docs.map { doc ->
        val cat = WardrobeCategory.fromId(doc.category)
        val steps = doc.dressingStepsPipe
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        WardrobeItem(
            id = doc.id,
            name = doc.name,
            category = cat,
            description = doc.description,
            creatorName = doc.creatorName.ifBlank { "Community Creator" },
            accentHex = when (cat) {
                WardrobeCategory.SAREE -> "#E11D48"
                WardrobeCategory.KURTI -> "#F472B6"
                WardrobeCategory.LEHENGA -> "#BE185D"
                WardrobeCategory.EVENING -> "#10B981"
                WardrobeCategory.WESTERN -> "#38BDF8"
                else -> "#A78BFA"
            },
            secondaryHex = "#FDE68A",
            modelUrlOrPath = doc.modelUrl,
            isLocalFile = false,
            isCommunityShared = true,
            dressingSteps = steps
        )
    }

    private fun resolveFileName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }.getOrNull()
}

/**
 * Shared singleton controller so Chat AI tools, Live Call AI tools, Home Screen,
 * and Creator Studio stay synchronized in real time.
 */
object AvatarStudioBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var dressingJob: Job? = null

    private val _state = MutableStateFlow(AvatarStudioUiState())
    val state: StateFlow<AvatarStudioUiState> = _state.asStateFlow()

    private var catalogSnapshot: List<WardrobeItem> = AvatarStudioCatalog.starterOutfits

    fun updateCatalogSnapshot(items: List<WardrobeItem>) {
        catalogSnapshot = items.ifEmpty { AvatarStudioCatalog.starterOutfits }
    }

    fun findMatchingOutfit(query: String): WardrobeItem {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return AvatarStudioCatalog.starterOutfits.first()
        val exact = catalogSnapshot.firstOrNull {
            it.name.lowercase().contains(clean) ||
                it.description.lowercase().contains(clean) ||
                it.category.id.equals(clean, ignoreCase = true)
        }
        if (exact != null) return exact
        val mappedCat = when {
            "শাড়ি" in clean || "শাড়ি" in clean || "saree" in clean || "sari" in clean || "shari" in clean -> WardrobeCategory.SAREE
            "কুর্তি" in clean || "kurti" in clean || "salwar" in clean -> WardrobeCategory.KURTI
            "লেহেঙ্গা" in clean || "lehenga" in clean -> WardrobeCategory.LEHENGA
            "পার্টি" in clean || "গাউন" in clean || "evening" in clean || "gown" in clean -> WardrobeCategory.EVENING
            "ডেনিম" in clean || "হুডি" in clean || "western" in clean || "jeans" in clean || "street" in clean -> WardrobeCategory.WESTERN
            "৩ডি" in clean || "custom" in clean || "glb" in clean || "vrm" in clean -> WardrobeCategory.CUSTOM
            else -> WardrobeCategory.CASUAL
        }
        return catalogSnapshot.firstOrNull { it.category == mappedCat && it.modelUrlOrPath.isNotBlank() }
            ?: catalogSnapshot.firstOrNull { it.category == mappedCat }
            ?: AvatarStudioCatalog.starterOutfits.first()
    }

    fun setBackdrop(backdrop: StudioBackdrop) {
        _state.value = _state.value.copy(backdrop = backdrop)
    }

    fun setCameraPreset(preset: AvatarCameraPreset) {
        _state.value = _state.value.copy(cameraPreset = preset)
    }

    fun toggleShowcasePortraitMode(enabled: Boolean) {
        _state.value = _state.value.copy(isShowcasePortraitMode = enabled)
    }

    fun setModelLoadStatus(error: String?, loadedLabel: String) {
        _state.value = _state.value.copy(
            modelLoadError = error,
            activeModelSlotLabel = loadedLabel
        )
    }

    fun triggerAction(action: AvatarAction, customPoseJson: String = "") {
        _state.value = _state.value.copy(
            activeAction = action,
            customPoseJson = customPoseJson,
            actionTriggerSeq = System.currentTimeMillis()
        )
    }

    /**
     * Always performs Maya's realistic, modest 4-stage Dressing Room styling sequence —
     * NEVER snaps outfits instantaneously or removes base layers inappropriately.
     */
    fun startStepByStepDressing(
        outfit: WardrobeItem,
        language: AppLanguage = AppLanguage.BANGLA,
        stepDelayMs: Long = 1450L
    ) {
        dressingJob?.cancel()
        val steps = outfit.dressingSteps.takeIf { it.size >= 4 } ?: defaultStepsFor(outfit, language)

        dressingJob = scope.launch {
            try {
                // Stage 1: Selecting outfit from wardrobe rack
                _state.value = _state.value.copy(
                    dressingStage = DressingStage(
                        stepIndex = 1,
                        title = stageTitle(1, language),
                        detail = steps[0],
                        progress = 0.25f
                    ),
                    activeAction = AvatarAction.THINK,
                    actionTriggerSeq = System.currentTimeMillis()
                )
                delay(stepDelayMs)

                // Stage 2: Putting on modest base layer / blouse / under-top
                _state.value = _state.value.copy(
                    dressingStage = DressingStage(
                        stepIndex = 2,
                        title = stageTitle(2, language),
                        detail = steps[1],
                        progress = 0.55f
                    ),
                    activeAction = AvatarAction.IDLE,
                    actionTriggerSeq = System.currentTimeMillis()
                )
                delay(stepDelayMs)

                // Stage 3: Styling main drape / outfit cleanly behind dressing room veil
                _state.value = _state.value.copy(
                    activeOutfit = outfit,
                    dressingStage = DressingStage(
                        stepIndex = 3,
                        title = stageTitle(3, language),
                        detail = steps[2],
                        progress = 0.85f
                    ),
                    activeAction = AvatarAction.IDLE,
                    actionTriggerSeq = System.currentTimeMillis()
                )
                delay(stepDelayMs)

                // Stage 4: Accessories, final spin reveal!
                _state.value = _state.value.copy(
                    activeOutfit = outfit,
                    dressingStage = DressingStage(
                        stepIndex = 4,
                        title = stageTitle(4, language),
                        detail = steps[3],
                        progress = 1.0f
                    ),
                    activeAction = AvatarAction.SPIN,
                    actionTriggerSeq = System.currentTimeMillis()
                )
                delay(1800L)

                // Settle gracefully into idle/happy reveal
                _state.value = _state.value.copy(
                    dressingStage = DressingStage(stepIndex = 0),
                    activeAction = AvatarAction.WAVE,
                    actionTriggerSeq = System.currentTimeMillis()
                )
            } catch (e: CancellationException) {
                _state.value = _state.value.copy(dressingStage = DressingStage(stepIndex = 0))
                throw e
            }
        }
    }

    private fun stageTitle(step: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> when (step) {
            1 -> "ধাপ ১/৪ · ওয়ার্ডরোব বাছাই"
            2 -> "ধাপ ২/৪ · বেস ও ব্লাউজ লেয়ার"
            3 -> "ধাপ ৩/৪ · শাড়ি / পোশাক ড্রেপিং"
            else -> "ধাপ ৪/৪ · সাজসজ্জা ও ফাইনাল লুক"
        }
        AppLanguage.HINDI -> when (step) {
            1 -> "चरण 1/4 · अलमारी से चुनाव"
            2 -> "चरण 2/4 · बेस और ब्लाउज़ लेयर"
            3 -> "चरण 3/4 · ड्रेस व पल्लू सेटिंग"
            else -> "चरण 4/4 · ज्वेलरी व फाइनल पोज़"
        }
        AppLanguage.ENGLISH -> when (step) {
            1 -> "Step 1/4 · Wardrobe Selection"
            2 -> "Step 2/4 · Base Layer & Fit"
            3 -> "Step 3/4 · Outfit Draping"
            else -> "Step 4/4 · Accessories & Reveal"
        }
    }

    private fun defaultStepsFor(outfit: WardrobeItem, lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.BANGLA -> listOf(
            "ওয়ার্ডরোব কালেকশন থেকে '${outfit.name}' বাছাই করা হচ্ছে",
            "মার্জিত বেস টপ ও ফিটিং লেয়ার প্রস্তুত করা হচ্ছে",
            "ড্রেসিং রুম পর্দার আড়ালে '${outfit.name}' ধাপে ধাপে পরা হচ্ছে",
            "গয়না, চুল এবং ফাইনাল স্টুডিও লুকে মায়া প্রস্তুত!"
        )
        AppLanguage.HINDI -> listOf(
            "वॉर्डरोब से '${outfit.name}' चुना जा रहा है",
            "सही बेस लेयर और फिटिंग तैयार की जा रही है",
            "ड्रेसिंग रूम पर्दे के पीछे '${outfit.name}' पहना जा रहा है",
            "गहने, हेयरस्टाइल और फाइनल स्टूडियो पोज़ तैयार!"
        )
        AppLanguage.ENGLISH -> listOf(
            "Selecting '${outfit.name}' from the studio wardrobe rack",
            "Preparing the modest base top and tailored fit",
            "Draping and styling '${outfit.name}' behind the dressing veil",
            "Adding accessories, hair finishing, and reveal pose!"
        )
    }
}
