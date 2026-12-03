package com.nimroddayan.clipit.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

/** Longer codes make a CODE_128 barcode too dense for a scanner to read off a phone. */
private const val MAX_BARCODE_LENGTH = 40

/**
 * What a scanner should read for [value]. Spaces only group the digits for people, and messages in Hebrew
 * carry invisible direction marks; neither is part of the code. Every other character is kept as it is.
 */
fun scanValue(value: String): String = value.filterNot { it.isWhitespace() || it.category == CharCategory.FORMAT }

/** The modules of a QR code or barcode, or null if [content] can't be written in that [format]. */
fun scanMatrix(content: String, format: BarcodeFormat, width: Int, height: Int): BitMatrix? {
    if (content.isEmpty() || (format == BarcodeFormat.CODE_128 && content.length > MAX_BARCODE_LENGTH)) return null
    // Named only when needed, because some scanners stumble over a QR code that declares its character set.
    val hints = if (content.all { it.code < 128 }) emptyMap() else mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
    return runCatching { MultiFormatWriter().encode(content, format, width, height, hints) }.getOrNull()
}
