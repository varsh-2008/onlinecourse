package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic password hashing and input validation helper.
 * Uses PBKDF2WithHmacSHA256 with a 16-byte random salt and constant-time comparison.
 * Plain-text passwords are NEVER stored in SQLite or logged.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class HashedPassword(
        val saltBase64: String,
        val hashBase64: String
    )

    fun hashPassword(password: String): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(password.toCharArray(), salt)
        return HashedPassword(
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        )
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val actualHash = pbkdf2(password.toCharArray(), salt)
            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

object InputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val CODE_REGEX = Regex("^[A-Z]{2,5}[0-9]{2,4}$")

    fun validateRegistration(fullName: String, email: String, password: String): String? {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.length < 2) return "Full name must be at least 2 characters."
        if (!EMAIL_REGEX.matches(trimmedEmail)) return "Please enter a valid email address."
        if (password.length < 8) return "Password must be at least 8 characters long."
        if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) {
            return "Password must include at least one letter and one number."
        }
        return null
    }

    fun validateEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    fun validateCourseInput(
        code: String,
        title: String,
        instructor: String,
        duration: String,
        feeText: String,
        capacityText: String
    ): String? {
        val cleanCode = code.trim().uppercase()
        if (!CODE_REGEX.matches(cleanCode)) {
            return "Course code must look like CS101 or DS204."
        }
        if (title.trim().length < 4) return "Course title must be at least 4 characters."
        if (instructor.trim().length < 3) return "Instructor name must be at least 3 characters."
        if (duration.trim().isEmpty()) return "Please enter course duration (e.g., 8 Weeks)."
        val fee = feeText.toDoubleOrNull()
        if (fee == null || fee < 0.0 || fee > 50000.0) {
            return "Please enter a valid fee between 0 and 50,000."
        }
        val cap = capacityText.toIntOrNull()
        if (cap == null || cap < 1 || cap > 5000) {
            return "Course capacity must be an integer between 1 and 5,000."
        }
        return null
    }
}
