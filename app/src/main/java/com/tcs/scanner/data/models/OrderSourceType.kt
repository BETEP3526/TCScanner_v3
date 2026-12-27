package com.tcs.scanner.data.models

/**
 * Тип источника заказа: TXT (1С) или CSV.
 */
sealed class OrderSourceType {
    object TXT : OrderSourceType()
    object CSV : OrderSourceType()
}
