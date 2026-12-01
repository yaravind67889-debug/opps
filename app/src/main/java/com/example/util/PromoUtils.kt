package com.example.util

data class BuyXGetYPromo(
    val buyCount: Int,
    val freeCount: Int
)

object PromoUtils {

    fun parsePromoOffer(promoOffer: String): BuyXGetYPromo? {
        val clean = promoOffer.trim().uppercase()
        return when {
            clean.isBlank() || clean == "NONE" -> null
            clean == "BUY_1_GET_1" -> BuyXGetYPromo(1, 1)
            clean == "BUY_2_GET_2" -> BuyXGetYPromo(2, 2)
            clean == "BUY_3_GET_1" -> BuyXGetYPromo(3, 1)
            clean.startsWith("BUY_X_GET_Y_") -> {
                val parts = clean.removePrefix("BUY_X_GET_Y_").split("_")
                val x = parts.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(1) ?: return null
                val y = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: return null
                BuyXGetYPromo(x, y)
            }
            else -> null
        }
    }

    fun formatPromoOffer(buyCount: Int, freeCount: Int): String {
        val x = buyCount.coerceIn(1, 99)
        val y = freeCount.coerceIn(1, 99)
        return when {
            x == 1 && y == 1 -> "BUY_1_GET_1"
            x == 2 && y == 2 -> "BUY_2_GET_2"
            x == 3 && y == 1 -> "BUY_3_GET_1"
            else -> "BUY_X_GET_Y_${x}_${y}"
        }
    }

    fun getEffectiveCodesCount(promoOffer: String, quantity: Int): Int {
        val q = quantity.coerceAtLeast(1)
        val promo = parsePromoOffer(promoOffer) ?: return q
        return q + (q / promo.buyCount) * promo.freeCount
    }

    fun getMinimumStockForOneOrder(promoOffer: String, quantity: Int = 1): Int {
        return getEffectiveCodesCount(promoOffer, quantity)
    }

    fun getShortBadgeLabel(promoOffer: String): String? {
        val promo = parsePromoOffer(promoOffer) ?: return null
        return "BUY ${promo.buyCount} GET ${promo.freeCount}"
    }

    fun getCompactPillLabel(promoOffer: String): String? {
        val promo = parsePromoOffer(promoOffer) ?: return null
        return "${promo.buyCount}+${promo.freeCount}"
    }

    fun describePromo(promoOffer: String): String {
        val promo = parsePromoOffer(promoOffer) ?: return "Standard Order"
        return "Buy ${promo.buyCount} Get ${promo.freeCount} Free"
    }
}
