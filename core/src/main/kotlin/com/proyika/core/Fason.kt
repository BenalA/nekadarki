package com.proyika.core

import java.time.YearMonth

/** Fason yıkama takibi: fabrikaya giden/geri gelen m², yıkama bedeli, ödenen ve kalan borç. */
object Fason {

    data class Account(
        val factory: Factory,
        val sentM2: Double,
        val returnedM2: Double,
        val washingFee: Kurus,
        val paid: Kurus,
        val lastShipment: FactoryShipment?,
    ) {
        val atFactoryM2: Double get() = (sentM2 - returnedM2).coerceAtLeast(0.0)
        val debt: Kurus get() = washingFee - paid
    }

    /** month = null ise tüm zamanlar. Borç her zaman tüm zamanlar üzerinden hesaplanır. */
    fun account(data: AppData, factory: Factory, month: YearMonth? = null): Account {
        fun inPeriod(ms: Long) = month == null || YearMonth.from(Format.localDate(ms)) == month
        val shipments = data.shipments.filter { it.factoryId == factory.id }
        val returns = data.factoryReturns.filter { it.factoryId == factory.id }
        val payments = data.factoryPayments.filter { it.factoryId == factory.id }
        return Account(
            factory = factory,
            sentM2 = shipments.filter { inPeriod(it.at) }.sumOf { it.areaM2 },
            returnedM2 = returns.filter { inPeriod(it.at) }.sumOf { it.areaM2 },
            washingFee = shipments.sumOf { it.total },
            paid = payments.sumOf { it.amount },
            lastShipment = shipments.maxByOrNull { it.at },
        )
    }

    fun accounts(data: AppData, month: YearMonth? = null): List<Account> = data.factories.map { account(data, it, month) }

    /** Fabrika fiyat listesinden sevkiyat satırı oluşturur. */
    fun line(factory: Factory, type: CarpetType, areaM2: Double, pieces: Int): ShipmentLine =
        ShipmentLine(type, areaM2, pieces, factory.prices[type] ?: 0)

    fun shipmentReturned(data: AppData, shipment: FactoryShipment): Double =
        data.factoryReturns.filter { it.shipmentId == shipment.id }.sumOf { it.areaM2 }

    fun shipmentAtFactory(data: AppData, shipment: FactoryShipment): Boolean =
        shipmentReturned(data, shipment) + 0.001 < shipment.areaM2
}
