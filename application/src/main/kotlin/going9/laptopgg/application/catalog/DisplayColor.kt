package going9.laptopgg.application.catalog

import java.math.BigDecimal
import java.net.URI

/** Gamut coverage and color difference are independent observations, not convertible measures. */
data class DisplayColor(
    val colorGamut: String? = null,
    val gamutSourceUrl: String? = null,
    val deltaE: BigDecimal? = null,
    val deltaEQualifier: String? = null,
    val deltaEMethod: String? = null,
    val accuracySourceUrl: String? = null,
    val evidenceNote: String? = null,
) {
    fun accuracyLabel(): String? = deltaE?.let {
        val op = when (deltaEQualifier) { "LT" -> "<"; "LE" -> "≤"; else -> "=" }
        "ΔE $op ${it.stripTrailingZeros().toPlainString()}" + (deltaEMethod?.let { m -> " ($m)" } ?: "")
    }

    fun validated(): DisplayColor {
        fun String?.clean() = this?.trim()?.takeIf { it.isNotEmpty() }
        val c = copy(colorGamut = colorGamut.clean(), gamutSourceUrl = gamutSourceUrl.clean(),
            deltaEQualifier = deltaEQualifier.clean(), deltaEMethod = deltaEMethod.clean(),
            accuracySourceUrl = accuracySourceUrl.clean(), evidenceNote = evidenceNote.clean())
        with(c) {
            require(colorGamut == null || (colorGamut.length <= 255 && colorGamut.split(',').all {
                GAMUT.matches(it.trim())
            })) { "색 공간과 원문 수치를 입력하세요. 예: sRGB 100%, DCI-P3 95%" }
            require((colorGamut == null) == (gamutSourceUrl == null)) { "색역과 해당 출처를 함께 입력하세요." }
            require(deltaE == null || (deltaE >= BigDecimal.ZERO && deltaE <= BigDecimal("999") &&
                deltaE.stripTrailingZeros().scale() <= 4)) { "ΔE 수치는 0~999, 소수점 이하 최대 4자리입니다." }
            require(if (deltaE == null) deltaEQualifier == null && deltaEMethod == null && accuracySourceUrl == null
                else deltaEQualifier in setOf("LT", "LE", "EQ") && accuracySourceUrl != null) {
                "ΔE 수치, 비교 기호, 정확도 출처를 함께 입력하세요."
            }
            require((deltaEMethod?.length ?: 0) <= 255 && (evidenceNote?.length ?: 0) <= 1000) { "근거 설명이 너무 깁니다." }
            listOfNotNull(gamutSourceUrl, accuracySourceUrl).forEach { url ->
                val uri = runCatching { URI(url) }.getOrNull()
                require(url.length <= 2048 && uri?.scheme.equals("https",true) && uri?.host != null && uri.rawUserInfo == null) {
                    "출처는 HTTPS 웹 주소로 입력하세요."
                }
            }
        }
        return c
    }

    companion object {
        // Preserve the source's qualifier, coverage/volume and values above 100% rather than converting gamuts.
        private val GAMUT = Regex("""(?:sRGB|DCI-P3|Display P3|P3|Adobe RGB|NTSC|BT\.2020|Rec\.2020|Rec\.709)(?:\s+[^,\p{Cntrl}]{1,64})?""", RegexOption.IGNORE_CASE)
    }
}
