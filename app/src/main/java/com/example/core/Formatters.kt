package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object Formatters {
    private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun rupee(amount: Double, showDecimals: Boolean = false): String {
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            minimumFractionDigits = if (showDecimals) 2 else 0
            maximumFractionDigits = if (showDecimals) 2 else 0
        }
        return formatter.format(amount)
    }

    fun compactRupee(amount: Double): String {
        return when {
            amount >= 10000000 -> "₹%.2fCr".format(indianLocale, amount / 10000000.0)
            amount >= 100000 -> "₹%.1fL".format(indianLocale, amount / 100000.0)
            amount >= 1000 -> "₹%.1fK".format(indianLocale, amount / 1000.0)
            else -> rupee(amount)
        }
    }

    fun dateTime(millis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", indianLocale)
        return fmt.format(Date(millis))
    }

    fun shortDate(millis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yy", indianLocale)
        return fmt.format(Date(millis))
    }

    fun dayLabel(millis: Long): String {
        val fmt = SimpleDateFormat("EEE", indianLocale)
        return fmt.format(Date(millis))
    }

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfWeekMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        return cal.timeInMillis
    }

    fun startOfMonthMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun generateOrderNumber(): String {
        val datePart = SimpleDateFormat("yyMMdd", indianLocale).format(Date())
        val randPart = (1000..9999).random()
        return "GSP-$datePart-$randPart"
    }

    fun categoryDrawableRes(category: String): Int {
        return when (category) {
            "Grooming", "Health & Care" -> R.drawable.img_cat_care_1798223254476
            "Accessories", "Toys" -> R.drawable.img_cat_toys_1798223254929
            else -> R.drawable.img_cat_food_1798223252391
        }
    }

    /**
     * Converts a stored imageUrl (HTTPS URL, Base64 data URI, or empty) into a Coil-compatible model.
     */
    fun toCoilModel(imageUrl: String, category: String): Any {
        if (imageUrl.startsWith("data:image", ignoreCase = true)) {
            val comma = imageUrl.indexOf(',')
            if (comma > 0 && comma < imageUrl.length - 1) {
                return try {
                    Base64.decode(imageUrl.substring(comma + 1), Base64.DEFAULT)
                } catch (_: IllegalArgumentException) {
                    categoryDrawableRes(category)
                }
            }
        }
        if (imageUrl.startsWith("https://", ignoreCase = true) ||
            imageUrl.startsWith("http://", ignoreCase = true)
        ) {
            return imageUrl
        }
        return categoryDrawableRes(category)
    }

    /**
     * Reads a picked gallery image via ContentResolver (zero permissions with Photo Picker),
     * resizes to max 320px and compresses JPEG so it fits safely inside a Firestore document.
     */
    fun compressUriToDataUri(context: Context, uri: Uri, maxDim: Int = 320): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return null

            val ratio = maxDim.toFloat() / max(original.width, original.height).toFloat()
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * ratio).roundToInt().coerceAtLeast(1),
                    (original.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else original

            val output = ByteArrayOutputStream()
            var quality = 70
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
            while (output.size() > 65_000 && quality > 30) {
                output.reset()
                quality -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
            }
            if (scaled !== original) scaled.recycle()
            original.recycle()

            val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            null
        }
    }
}
