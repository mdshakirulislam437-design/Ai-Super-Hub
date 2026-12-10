package com.example.data

import com.example.video.effects.AnimationCategory
import com.example.video.effects.AnimationDirection
import com.example.video.effects.AnimationStyle
import com.example.video.effects.ColorFilterCategory
import com.example.video.effects.KeyframeInterpolation
import com.example.video.effects.KeyframeProperty
import com.example.video.effects.VisualEffectType

data class EffectsStudioStrings(
    val effectsStudioTitle: String = "Effects Studio",
    val colorCorrectionTitle: String = "Color Correction",
    val filterLibraryTitle: String = "Filter Library",
    val visualEffectsTitle: String = "Visual Effects",
    val transitionLibraryTitle: String = "Transition Library",
    val animationTitle: String = "Clip Animation",
    val keyframeEditorTitle: String = "Keyframe Editor",
    val effectPreviewTitle: String = "Effect Preview & Compare",
    val presetManagerTitle: String = "Effect Presets",
    val searchEffectsHint: String = "Search filters, effects & presets...",
    val selectVisualClipHint: String = "Select a video, image, overlay, or text clip to apply effects.",
    val targetClipLabel: String = "Target Clip",
    val favoritesHeader: String = "Favorites",
    val recentEffectsHeader: String = "Recent Effects",
    val quickPresetsHeader: String = "Quick Presets",
    val toolsSectionHeader: String = "Studio Tools",
    val beforeAfterOriginalLabel: String = "Original (Before)",
    val beforeAfterEditedLabel: String = "Edited (After)",
    val beforeAfterToggleLabel: String = "Before / After",
    val splitCompareLabel: String = "Split Compare",
    val exportableBadge: String = "Exported in MP4",
    val previewOnlyBadge: String = "Preview-Only",
    val previewOnlyWarning: String = "Spatial shaders (Blur, Glow, Vignette, Grain, Sharpen, Light Effects) and multi-clip dissolves render live in preview; Media3 exports color/tint/fade/keyframe motion.",
    val resetAllAction: String = "Reset All",
    val resetParamAction: String = "Reset",
    val applyAction: String = "Apply",
    val removeAction: String = "Remove",
    val savePresetAction: String = "Save as Preset",
    val presetNameHint: String = "Preset name...",
    val createCustomFilterAction: String = "Create Custom Filter",
    val customFilterNameHint: String = "Custom filter name...",
    val renamePresetAction: String = "Rename Preset",
    val copyEffectsAction: String = "Copy Effects",
    val pasteEffectsAction: String = "Paste Effects",
    val copyTransitionAction: String = "Copy Transition",
    val applyAllClipsAction: String = "Apply to Track Clips",
    val addToEffectsTrackAction: String = "Add to Effects Track",
    val enableEffectLabel: String = "Enabled",
    val intensityLabel: String = "Intensity",
    val durationLabel: String = "Duration",
    val delayLabel: String = "Delay",
    val strengthLabel: String = "Strength",
    val directionLabel: String = "Direction",
    val startTimeLabel: String = "Start",
    val endTimeLabel: String = "End",
    val addKeyframeAction: String = "Add / Update Keyframe",
    val moveKeyframeForwardAction: String = "+0.2s",
    val moveKeyframeBackAction: String = "-0.2s",
    val keyframeValueLabel: String = "Value",
    val interpolationLabel: String = "Interpolation",
    val noKeyframesHint: String = "Scrub playhead inside clip and tap Add Keyframe to animate values over time.",
    val audioAnimationGuard: String = "Audio clips do not support visual animations. Select a video, image, text, sticker, or overlay clip.",
    val builtInPresetsHeader: String = "Built-in Presets",
    val customPresetsHeader: String = "My Saved Presets",
    val noCustomPresetsHint: String = "Adjust color, filters, or effects and tap Save as Preset to reuse them.",
    val paramBrightness: String = "Brightness",
    val paramContrast: String = "Contrast",
    val paramSaturation: String = "Saturation",
    val paramExposure: String = "Exposure",
    val paramTemperature: String = "Temperature",
    val paramTint: String = "Tint",
    val paramHighlights: String = "Highlights",
    val paramShadows: String = "Shadows",
    val paramSharpness: String = "Sharpness",
    val paramVignette: String = "Vignette",
    val catCinematic: String = "Cinematic",
    val catWarm: String = "Warm",
    val catCool: String = "Cool",
    val catVintage: String = "Vintage",
    val catRetro: String = "Retro",
    val catBlackAndWhite: String = "B&W",
    val catSepia: String = "Sepia",
    val catVivid: String = "Vivid",
    val catMoody: String = "Moody",
    val catPortrait: String = "Portrait",
    val catTravel: String = "Travel",
    val catVlog: String = "Vlog",
    val catCustom: String = "Custom",
    val fxBlur: String = "Blur",
    val fxBackgroundBlur: String = "Background Blur",
    val fxGlow: String = "Glow",
    val fxVignette: String = "Vignette",
    val fxGrain: String = "Film Grain",
    val fxSharpen: String = "Sharpen",
    val fxColorTint: String = "Color Tint",
    val fxFade: String = "Fade Envelope",
    val fxLightEffects: String = "Light Leak",
    val fxMotion: String = "Dynamic Motion",
    val animIn: String = "In",
    val animOut: String = "Out",
    val animLoop: String = "Loop",
    val animCustom: String = "Custom",
    val dirLeft: String = "Left",
    val dirRight: String = "Right",
    val dirUp: String = "Up",
    val dirDown: String = "Down",
    val dirCenter: String = "Center",
    val propPosX: String = "Position X",
    val propPosY: String = "Position Y",
    val propScale: String = "Scale",
    val propRotation: String = "Rotation",
    val propOpacity: String = "Opacity",
    val propEffectIntensity: String = "FX Intensity",
    val interpLinear: String = "Linear",
    val interpEaseIn: String = "Ease In",
    val interpEaseOut: String = "Ease Out",
    val interpEaseInOut: String = "Ease In-Out",
    val activeBreakdownHeader: String = "Active Pipeline Breakdown"
) {
    fun categoryLabel(category: ColorFilterCategory): String = when (category) {
        ColorFilterCategory.CINEMATIC -> catCinematic
        ColorFilterCategory.WARM -> catWarm
        ColorFilterCategory.COOL -> catCool
        ColorFilterCategory.VINTAGE -> catVintage
        ColorFilterCategory.RETRO -> catRetro
        ColorFilterCategory.BLACK_AND_WHITE -> catBlackAndWhite
        ColorFilterCategory.SEPIA -> catSepia
        ColorFilterCategory.VIVID -> catVivid
        ColorFilterCategory.MOODY -> catMoody
        ColorFilterCategory.PORTRAIT -> catPortrait
        ColorFilterCategory.TRAVEL -> catTravel
        ColorFilterCategory.VLOG -> catVlog
        ColorFilterCategory.CUSTOM -> catCustom
    }

    fun visualEffectLabel(type: VisualEffectType): String = when (type) {
        VisualEffectType.BLUR -> fxBlur
        VisualEffectType.BACKGROUND_BLUR -> fxBackgroundBlur
        VisualEffectType.GLOW -> fxGlow
        VisualEffectType.VIGNETTE -> fxVignette
        VisualEffectType.GRAIN -> fxGrain
        VisualEffectType.SHARPEN -> fxSharpen
        VisualEffectType.COLOR_TINT -> fxColorTint
        VisualEffectType.FADE -> fxFade
        VisualEffectType.LIGHT_EFFECTS -> fxLightEffects
        VisualEffectType.MOTION -> fxMotion
    }

    fun animationCategoryLabel(category: AnimationCategory): String = when (category) {
        AnimationCategory.IN -> animIn
        AnimationCategory.OUT -> animOut
        AnimationCategory.LOOP -> animLoop
        AnimationCategory.CUSTOM -> animCustom
    }

    fun animationStyleLabel(style: AnimationStyle): String =
        style.wireId.replace('_', ' ').replaceFirstChar { it.uppercase() }

    fun directionLabel(direction: AnimationDirection): String = when (direction) {
        AnimationDirection.LEFT -> dirLeft
        AnimationDirection.RIGHT -> dirRight
        AnimationDirection.UP -> dirUp
        AnimationDirection.DOWN -> dirDown
        AnimationDirection.CENTER -> dirCenter
    }

    fun keyframePropertyLabel(property: KeyframeProperty): String = when (property) {
        KeyframeProperty.POSITION_X -> propPosX
        KeyframeProperty.POSITION_Y -> propPosY
        KeyframeProperty.SCALE -> propScale
        KeyframeProperty.ROTATION -> propRotation
        KeyframeProperty.OPACITY -> propOpacity
        KeyframeProperty.EFFECT_INTENSITY -> propEffectIntensity
    }

    fun interpolationLabel(interp: KeyframeInterpolation): String = when (interp) {
        KeyframeInterpolation.LINEAR -> interpLinear
        KeyframeInterpolation.EASE_IN -> interpEaseIn
        KeyframeInterpolation.EASE_OUT -> interpEaseOut
        KeyframeInterpolation.EASE_IN_OUT -> interpEaseInOut
    }
}

fun localizedEffectsStudioStrings(langCode: String): EffectsStudioStrings = when (langCode) {
    "bn" -> EffectsStudioStrings(
        effectsStudioTitle = "ইফেক্টস স্টুডিও",
        colorCorrectionTitle = "রঙ সংশোধন",
        filterLibraryTitle = "ফিল্টার লাইব্রেরি",
        visualEffectsTitle = "ভিজ্যুয়াল ইফেক্টস",
        transitionLibraryTitle = "ট্রানজিশন লাইব্রেরি",
        animationTitle = "ক্লিপ অ্যানিমেশন",
        keyframeEditorTitle = "কীফ্রেম এডিটর",
        effectPreviewTitle = "প্রিভিউ ও তুলনা",
        presetManagerTitle = "ইফেক্ট প্রিসেট",
        searchEffectsHint = "ফিল্টার, ইফেক্ট বা প্রিসেট খুঁজুন...",
        selectVisualClipHint = "ইফেক্ট প্রয়োগ করতে ভিডিও, ছবি, ওভারলে বা টেক্সট ক্লিপ নির্বাচন করুন।",
        targetClipLabel = "টার্গেট ক্লিপ",
        favoritesHeader = "পছন্দসই",
        recentEffectsHeader = "সাম্প্রতিক ইফেক্ট",
        quickPresetsHeader = "দ্রুত প্রিসেট",
        toolsSectionHeader = "স্টুডিও টুলস",
        beforeAfterOriginalLabel = "মূল (আগে)",
        beforeAfterEditedLabel = "সম্পাদিত (পরে)",
        beforeAfterToggleLabel = "আগে / পরে",
        splitCompareLabel = "স্প্লিট তুলনা",
        exportableBadge = "MP4-এ এক্সপোর্ট হবে",
        previewOnlyBadge = "শুধুমাত্র প্রিভিউ",
        resetAllAction = "সব রিসেট",
        resetParamAction = "রিসেট",
        applyAction = "প্রয়োগ করুন",
        removeAction = "সরান",
        savePresetAction = "প্রিসেট হিসেবে সংরক্ষণ",
        createCustomFilterAction = "কাস্টম ফিল্টার তৈরি করুন",
        addToEffectsTrackAction = "ইফেক্টস ট্র্যাকে যোগ করুন",
        intensityLabel = "তীব্রতা",
        durationLabel = "সময়কাল",
        delayLabel = "বিলম্ব",
        strengthLabel = "শক্তি",
        directionLabel = "দিক",
        addKeyframeAction = "কীফ্রেম যোগ / আপডেট",
        paramBrightness = "উজ্জ্বলতা",
        paramContrast = "কনট্রাস্ট",
        paramSaturation = "স্যাচুরেশন",
        paramExposure = "এক্সপোজার",
        paramTemperature = "তাপমাত্রা",
        paramTint = "টিন্ট",
        paramHighlights = "হাইলাইটস",
        paramShadows = "শ্যাডো",
        paramSharpness = "শার্পনেস",
        paramVignette = "ভিগনেট"
    )
    "hi" -> EffectsStudioStrings(
        effectsStudioTitle = "इफेक्ट्स स्टूडियो",
        colorCorrectionTitle = "कलर करेक्शन",
        filterLibraryTitle = "फ़िल्टर लाइब्रेरी",
        visualEffectsTitle = "विजुअल इफेक्ट्स",
        transitionLibraryTitle = "ट्रांज़िशन लाइब्रेरी",
        animationTitle = "क्लिप एनिमेशन",
        keyframeEditorTitle = "कीफ़्रेम एडिटर",
        effectPreviewTitle = "प्रीव्यू और तुलना",
        presetManagerTitle = "इफेक्ट प्रीसेट",
        beforeAfterToggleLabel = "पहले / बाद में",
        splitCompareLabel = "स्प्लिट तुलना",
        exportableBadge = "MP4 में एक्सपोर्ट",
        previewOnlyBadge = "केवल प्रीव्यू",
        resetAllAction = "सभी रीसेट करें",
        applyAction = "लागू करें",
        removeAction = "हटाएं",
        savePresetAction = "प्रीसेट सहेजें",
        addKeyframeAction = "कीफ़्रेम जोड़ें / अपडेट करें",
        paramBrightness = "चमक",
        paramContrast = "कंट्रास्ट",
        paramSaturation = "सैचुरेशन",
        paramExposure = "एक्सपोज़र",
        paramTemperature = "टेम्परेचर",
        paramTint = "टिंट",
        paramHighlights = "हाइलाइट्स",
        paramShadows = "शैडोज़",
        paramSharpness = "शार्पनेस",
        paramVignette = "विग्नेट"
    )
    "ar" -> EffectsStudioStrings(
        effectsStudioTitle = "استوديو المؤثرات",
        colorCorrectionTitle = "تصحيح الألوان",
        filterLibraryTitle = "مكتبة الفلاتر",
        visualEffectsTitle = "المؤثرات البصرية",
        transitionLibraryTitle = "مكتبة الانتقالات",
        animationTitle = "حركة المقطع",
        keyframeEditorTitle = "محرر الإطارات المفتاحية",
        effectPreviewTitle = "المعاينة والمقارنة",
        presetManagerTitle = "الإعدادات المسبقة",
        beforeAfterToggleLabel = "قبل / بعد",
        splitCompareLabel = "مقارنة مقسمة",
        exportableBadge = "تصدير في MP4",
        previewOnlyBadge = "معاينة فقط",
        resetAllAction = "إعادة ضبط الكل",
        applyAction = "تطبيق",
        removeAction = "إزالة",
        savePresetAction = "حفظ كإعداد مسبق",
        addKeyframeAction = "إضافة / تحديث إطار مفتاحي",
        paramBrightness = "السطوع",
        paramContrast = "التباين",
        paramSaturation = "التشبع",
        paramExposure = "التعريض",
        paramTemperature = "الحرارة",
        paramTint = "الصبغة",
        paramHighlights = "الإبرازات",
        paramShadows = "الظلال",
        paramSharpness = "الحدة",
        paramVignette = "تظليل الحواف"
    )
    "ur" -> EffectsStudioStrings(
        effectsStudioTitle = "ایفیکٹس اسٹوڈیو",
        colorCorrectionTitle = "رنگ درستگی",
        filterLibraryTitle = "فلٹر لائبریری",
        visualEffectsTitle = "بصری ایفیکٹس",
        transitionLibraryTitle = "ٹرانزیشن لائبریری",
        animationTitle = "کلپ اینیمیشن",
        keyframeEditorTitle = "کی فریم ایڈیٹر",
        effectPreviewTitle = "پیش منظر اور موازنہ",
        presetManagerTitle = "ایفیکٹ پری سیٹس",
        beforeAfterToggleLabel = "پہلے / بعد",
        splitCompareLabel = "تقسیم موازنہ",
        exportableBadge = "MP4 میں ایکسپورٹ",
        previewOnlyBadge = "صرف پیش منظر",
        resetAllAction = "سب ری سیٹ",
        applyAction = "لاگو کریں",
        removeAction = "ہٹائیں",
        savePresetAction = "پری سیٹ محفوظ کریں",
        addKeyframeAction = "کی فریم شامل / اپ ڈیٹ کریں"
    )
    "fa" -> EffectsStudioStrings(
        effectsStudioTitle = "استودیو جلوه‌ها",
        colorCorrectionTitle = "تصحیح رنگ",
        filterLibraryTitle = "کتابخانه فیلترها",
        visualEffectsTitle = "جلوه‌های بصری",
        transitionLibraryTitle = "کتابخانه ترنزیشن‌ها",
        animationTitle = "انیمیشن کلیپ",
        keyframeEditorTitle = "ویرایشگر فریم کلیدی",
        effectPreviewTitle = "پیش‌نمایش و مقایسه",
        presetManagerTitle = "پریست‌های جلوه",
        beforeAfterToggleLabel = "قبل / بعد",
        splitCompareLabel = "مقایسه دوگانه",
        exportableBadge = "خروجی در MP4",
        previewOnlyBadge = "فقط پیش‌نمایش",
        resetAllAction = "بازنشانی همه",
        applyAction = "اعمال",
        removeAction = "حذف",
        savePresetAction = "ذخیره پریست",
        addKeyframeAction = "افزودن / به‌روزرسانی فریم کلیدی"
    )
    "es" -> EffectsStudioStrings(
        effectsStudioTitle = "Estudio de Efectos",
        colorCorrectionTitle = "Corrección de Color",
        filterLibraryTitle = "Biblioteca de Filtros",
        visualEffectsTitle = "Efectos Visuales",
        transitionLibraryTitle = "Transiciones",
        animationTitle = "Animación de Clip",
        keyframeEditorTitle = "Editor de Keyframes",
        effectPreviewTitle = "Vista Previa y Comparar",
        presetManagerTitle = "Preajustes de Efectos",
        beforeAfterToggleLabel = "Antes / Después",
        splitCompareLabel = "Vista Dividida",
        exportableBadge = "Exportado en MP4",
        previewOnlyBadge = "Solo Vista Previa",
        resetAllAction = "Restablecer Todo",
        applyAction = "Aplicar",
        removeAction = "Quitar",
        savePresetAction = "Guardar Preajuste",
        addKeyframeAction = "Añadir / Actualizar Keyframe",
        paramBrightness = "Brillo",
        paramContrast = "Contraste",
        paramSaturation = "Saturación",
        paramExposure = "Exposición",
        paramTemperature = "Temperatura",
        paramTint = "Tinte",
        paramHighlights = "Altas luces",
        paramShadows = "Sombras",
        paramSharpness = "Nitidez",
        paramVignette = "Viñeta"
    )
    "fr" -> EffectsStudioStrings(
        effectsStudioTitle = "Studio d'Effets",
        colorCorrectionTitle = "Correction Couleur",
        filterLibraryTitle = "Bibliothèque de Filtres",
        visualEffectsTitle = "Effets Visuels",
        transitionLibraryTitle = "Transitions",
        animationTitle = "Animation de Clip",
        keyframeEditorTitle = "Éditeur d'Images Clés",
        effectPreviewTitle = "Aperçu & Comparaison",
        presetManagerTitle = "Préréglages d'Effets",
        beforeAfterToggleLabel = "Avant / Après",
        splitCompareLabel = "Vue Scindée",
        exportableBadge = "Exporté en MP4",
        previewOnlyBadge = "Aperçu Seul",
        resetAllAction = "Tout Réinitialiser",
        applyAction = "Appliquer",
        removeAction = "Supprimer",
        savePresetAction = "Enregistrer Préréglage",
        addKeyframeAction = "Ajouter / Mettre à jour Image Clé",
        paramBrightness = "Luminosité",
        paramContrast = "Contraste",
        paramSaturation = "Saturation",
        paramExposure = "Exposition",
        paramTemperature = "Température",
        paramTint = "Teinte",
        paramHighlights = "Hautes lumières",
        paramShadows = "Ombres",
        paramSharpness = "Netteté",
        paramVignette = "Vignettage"
    )
    else -> EffectsStudioStrings()
}
