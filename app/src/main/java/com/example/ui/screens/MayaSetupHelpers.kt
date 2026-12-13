package com.example.ui.screens

import com.example.model.AppLanguage

object MayaSetupDefaults {
    fun greetingSample(lang: AppLanguage, name: String): String {
        val who = name.trim().ifBlank {
            when (lang) {
                AppLanguage.BANGLA -> "বন্ধু"
                AppLanguage.HINDI -> "दोस्त"
                AppLanguage.ENGLISH -> "friend"
            }
        }
        return when (lang) {
            AppLanguage.BANGLA -> "স্বাগতম $who! চলো তোমার পছন্দের মিষ্টি কণ্ঠ ও সম্পর্ক ঠিক করে নিই।"
            AppLanguage.HINDI -> "स्वागत है $who! चलिए आपकी पसंदीदा प्यारी आवाज़ और स्टाइल चुनते हैं।"
            AppLanguage.ENGLISH -> "Welcome $who! Let's personalize Maya's cute voice and style for you."
        }
    }
}
