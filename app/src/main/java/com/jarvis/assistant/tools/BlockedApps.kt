package com.jarvis.assistant.tools

/**
 * Code-enforced safety policies for sensitive apps, password/card fields, and risky tap actions.
 */
object BlockedApps {

    private val BLOCKED_KEYWORDS = listOf(
        "bank", "banking", "paypal", "venmo", "cashapp", "zelle", "revolut",
        "chase", "wellsfargo", "citibank", "hsbc", "barclays", "icici", "hdfc",
        "sbi", "axis", "kotak", "bkash", "nagad", "rocket", "paytm", "phonepe",
        "gpay", "googlepay", "wallet", "stripe", "wise", "monzo", "nubank",
        "binance", "coinbase", "metamask", "phantom", "trustwallet", "robinhood",
        "authenticator", "authy", "totp", "twofactor", "2fa", "duo",
        "bitwarden", "1password", "lastpass", "dashlane", "keepass", "nordpass",
        "keychain", "credential", "passkey", "passwordmanager", "password_manager"
    )

    private val BLOCKED_PACKAGES = setOf(
        "com.google.android.apps.authenticator2",
        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "com.bKash.customerapp",
        "com.konasl.nagad",
        "com.dbbl.mbs.apps.main",
        "com.paypal.android.p2pmobile",
        "com.venmo",
        "com.squareup.cash",
        "com.agilebits.onepassword",
        "com.x8bit.bitwarden",
        "com.lastpass.lpandroid",
        "com.dashlane",
        "com.authy.authy",
        "com.duosecurity.duomobile",
        "com.coinbase.android",
        "com.binance.dev",
        "io.metamask"
    )

    private val SENSITIVE_FIELD_KEYWORDS = listOf(
        "password", "passcode", "pin", "cvv", "cvc", "security code", "card number",
        "social security", "ssn", "aadhaar", "passport", "routing number"
    )

    private val RISKY_TAP_PHRASES = listOf(
        "confirm payment", "place order", "send", "post", "publish",
        "pay", "buy", "purchase", "order", "book", "checkout",
        "transfer", "delete", "remove", "unsend"
    )

    @Volatile
    private var customBlockedPackages: Set<String> = emptySet()

    fun setCustomBlockedPackages(packages: Set<String>) {
        customBlockedPackages = packages.map { it.lowercase() }.toSet()
    }

    fun isPackageBlocked(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        if (lower in BLOCKED_PACKAGES || lower in customBlockedPackages) return true
        return BLOCKED_KEYWORDS.any { keyword -> lower.contains(keyword) }
    }

    fun isAppNameBlocked(appName: String?): Boolean {
        if (appName.isNullOrBlank()) return false
        val lower = appName.lowercase().replace(" ", "")
        return BLOCKED_KEYWORDS.any { keyword -> lower.contains(keyword) }
    }

    fun isSensitiveField(isPassword: Boolean, label: String?): Boolean {
        if (isPassword) return true
        if (label.isNullOrBlank()) return false
        val lower = label.lowercase()
        return SENSITIVE_FIELD_KEYWORDS.any { lower.contains(it) }
    }

    fun containsLuhnCardNumber(text: String): Boolean {
        val regex = Regex("""(?:[\d][\s\-]?){13,19}""")
        return regex.findAll(text).any { match ->
            val digits = match.value.filter { it.isDigit() }
            digits.length in 13..19 && passesLuhn(digits)
        }
    }

    private fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var doubleNext = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (doubleNext) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleNext = !doubleNext
        }
        return sum % 10 == 0
    }

    fun requiresConfirmation(label: String?): Boolean {
        if (label.isNullOrBlank()) return false
        val lower = label.lowercase().trim()
        return RISKY_TAP_PHRASES.any { phrase ->
            lower == phrase ||
                lower.startsWith("$phrase ") ||
                lower.endsWith(" $phrase") ||
                lower.contains(" $phrase ")
        }
    }
}
