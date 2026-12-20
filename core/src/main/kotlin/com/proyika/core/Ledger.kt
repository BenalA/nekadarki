package com.proyika.core

import java.time.LocalDate
import java.time.YearMonth

/** Tahsilat, bakiye, finans özeti ve müşteri hesabı hesapları. */
object Ledger {

    fun couponAmount(data: AppData, order: Order): Kurus =
        order.couponId?.let { id -> data.coupons.firstOrNull { it.id == id }?.amount } ?: 0

    fun orderTotal(data: AppData, order: Order): Kurus =
        if (order.status == OrderStatus.IPTAL) 0 else Pricing.orderTotal(order, couponAmount(data, order))

    fun paidFor(data: AppData, orderId: String): Kurus = data.payments.filter { it.orderId == orderId }.sumOf { it.amount }

    fun balance(data: AppData, order: Order): Kurus = orderTotal(data, order) - paidFor(data, order.id)

    fun isPaid(data: AppData, order: Order): Boolean = balance(data, order) <= 0

    data class CustomerAccount(val total: Kurus, val paid: Kurus) {
        val balance: Kurus get() = total - paid
    }

    fun customerAccount(data: AppData, customerId: String): CustomerAccount {
        val orders = data.orders.filter { it.customerId == customerId && it.status != OrderStatus.IPTAL }
        return CustomerAccount(
            total = orders.sumOf { orderTotal(data, it) },
            paid = data.payments.filter { it.customerId == customerId }.sumOf { it.amount },
        )
    }

    data class Pending(val order: Order, val customer: Customer?, val total: Kurus, val paid: Kurus) {
        val balance: Kurus get() = total - paid
    }

    /** Bakiyesi kalan siparişler (büyükten küçüğe). */
    fun pendingCollections(data: AppData): List<Pending> = data.orders
        .filter { it.status != OrderStatus.IPTAL }
        .map { o -> Pending(o, data.customers.firstOrNull { it.id == o.customerId }, orderTotal(data, o), paidFor(data, o.id)) }
        .filter { it.balance > 0 }
        .sortedByDescending { it.balance }

    data class PeriodSummary(
        val serviceTotal: Kurus,
        val collected: Kurus,
        val pending: Kurus,
        val expenses: Kurus,
        val byMethod: Map<PaymentMethod, Kurus>,
        val byExpense: Map<ExpenseCategory, Kurus>,
        val orderCount: Int,
        val carpetM2: Double,
        val sofaSets: Int,
        val carpetOrders: Int,
        val sofaOrders: Int,
    )

    fun period(data: AppData, month: YearMonth): PeriodSummary {
        fun inMonth(ms: Long) = YearMonth.from(Format.localDate(ms)) == month
        val orders = data.orders.filter { it.status != OrderStatus.IPTAL && inMonth(it.createdAt) }
        val payments = data.payments.filter { inMonth(it.at) }
        val expenses = data.expenses.filter { inMonth(it.at) }
        return PeriodSummary(
            serviceTotal = orders.sumOf { orderTotal(data, it) },
            collected = payments.sumOf { it.amount },
            pending = pendingCollections(data).sumOf { it.balance },
            expenses = expenses.sumOf { it.amount },
            byMethod = PaymentMethod.entries.associateWith { m -> payments.filter { it.method == m }.sumOf { it.amount } },
            byExpense = ExpenseCategory.entries.associateWith { c -> expenses.filter { it.category == c }.sumOf { it.amount } }
                .filterValues { it > 0 },
            orderCount = orders.size,
            carpetM2 = orders.sumOf { Pricing.totalAreaM2(it.items) },
            sofaSets = orders.sumOf { o -> o.items.filter { it.kind == ItemKind.KOLTUK }.sumOf { it.quantity } },
            carpetOrders = orders.count { o -> o.items.any { it.kind == ItemKind.HALI } },
            sofaOrders = orders.count { o -> o.items.any { it.kind == ItemKind.KOLTUK } },
        )
    }

    /** Son n günün günlük tahsilatı (grafik için). */
    fun dailyCollections(data: AppData, today: LocalDate, days: Int = 7): List<Pair<LocalDate, Kurus>> =
        (days - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            d to data.payments.filter { Format.localDate(it.at) == d }.sumOf { it.amount }
        }

    /** Son hareketler: tahsilat (+) ve gider (−). */
    data class Movement(val at: Long, val amount: Kurus, val title: String)

    fun recentMovements(data: AppData, limit: Int = 10): List<Movement> {
        val p = data.payments.map { pay ->
            val c = data.customers.firstOrNull { it.id == pay.customerId }?.name ?: "Müşteri"
            Movement(pay.at, pay.amount, "${pay.method.label} • $c")
        }
        val e = data.expenses.map { Movement(it.at, -it.amount, "${it.category.label} gideri${if (it.note.isNotBlank()) " • ${it.note}" else ""}") }
        return (p + e).sortedByDescending { it.at }.take(limit)
    }

    /** Raporu CSV olarak dışa aktarır. */
    fun exportCsv(data: AppData): String = buildString {
        appendLine("Sipariş;Müşteri;Tarih;Durum;Hizmet;Tutar;Ödenen;Bakiye;Doğrudan maliyet;Katkı")
        data.orders.sortedBy { it.createdAt }.forEach { o ->
            val c = data.customers.firstOrNull { it.id == o.customerId }?.name ?: ""
            val total = orderTotal(data, o)
            val paid = paidFor(data, o.id)
            appendLine(
                listOf(
                    o.code, c, Format.localDate(o.createdAt).toString(), o.status.label, Pricing.summary(o.items),
                    Format.moneyInput(total), Format.moneyInput(paid), Format.moneyInput(total - paid),
                    Format.moneyInput(o.costs.total), Format.moneyInput(total - o.costs.total),
                ).joinToString(";") { it.replace(";", ",") },
            )
        }
    }
}
