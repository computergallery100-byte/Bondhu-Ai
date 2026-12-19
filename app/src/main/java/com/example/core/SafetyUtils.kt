package com.example.core

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

object SafetyUtils {
    private val HIGH_STAKES_PATTERNS = listOf(
        // Medical
        "doctor", "medicine", "symptom", "disease", "diagnosis", "prescription", "cancer",
        "heart attack", "blood pressure", "diabetes", "pregnancy", "dosage", "therapy",
        "ডাক্তার", "ওষুধ", "চিকিৎসা", "রোগ", "লক্ষণ", "জ্বর", "ডায়াবেটিস", "রক্তচাপ", "প্রেসক্রিপশন", "গর্ভধারণ",
        // Legal
        "lawyer", "lawsuit", "court", "legal advice", "contract", "crime", "arrest", "divorce", "visa law",
        "আইন", "আইনজীবী", "মামলা", "আদালত", "চুক্তি", "তালাক", "অপরাধ",
        // Financial
        "invest", "stock", "crypto", "loan", "mortgage", "tax", "bankruptcy", "financial advice", "mutual fund",
        "বিনিয়োগ", "শেয়ার", "ক্রিপ্টো", "ঋণ", "ট্যাক্স", "কর", "আর্থিক পরামর্শ"
    )

    fun isHighStakesTopic(text: String): Boolean {
        val lower = text.lowercase()
        return HIGH_STAKES_PATTERNS.any { it in lower }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun friendlyAiError(error: Throwable, isBengali: Boolean): String {
        val raw = error.message.orEmpty().lowercase()
        return when {
            "app check" in raw || "403" in raw -> if (isBengali) {
                "সিকিউরিটি ভেরিফিকেশন (App Check) ব্যর্থ হয়েছে। অনুগ্রহ করে Firebase কনফিগারেশন পরীক্ষা করুন।"
            } else {
                "App Check verification failed (403). Please verify Firebase App Check configuration."
            }
            "quota" in raw || "429" in raw || "resource exhausted" in raw -> if (isBengali) {
                "এই মুহূর্তে অনুরোধের সীমা শেষ হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
            } else {
                "AI quota or rate limit reached (429). Please wait a moment and try again."
            }
            "network" in raw || "unable to resolve host" in raw || "connect" in raw -> if (isBengali) {
                "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না। নেটওয়ার্ক চেক করে পুনরায় চেষ্টা করুন।"
            } else {
                "No internet connection detected. Please check your network and retry."
            }
            "timeout" in raw || "deadline" in raw -> if (isBengali) {
                "উত্তর পেতে বেশি সময় লাগছে। আবার চেষ্টা করুন।"
            } else {
                "The request timed out. Please try again."
            }
            else -> error.localizedMessage ?: if (isBengali) {
                "দুঃখিত, উত্তর তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
            } else {
                "Unable to generate a response right now. Please try again."
            }
        }
    }
}
