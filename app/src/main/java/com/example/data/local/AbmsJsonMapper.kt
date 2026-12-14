package com.example.data.local

import com.example.model.SaleCartLine
import com.example.model.ShipmentPartyItem
import com.example.model.ShipmentPaymentEntry
import org.json.JSONArray
import org.json.JSONObject

object AbmsJsonMapper {

    fun serializeCartLines(lines: List<SaleCartLine>): String {
        val arr = JSONArray()
        lines.forEach { line ->
            arr.put(JSONObject().apply {
                put("itemId", line.itemId)
                put("skuId", line.skuId)
                put("skuName", line.skuName)
                put("qty", line.qty)
                put("costPkr", line.costPkr)
                put("unitPrice", line.unitPrice)
                put("inHandBefore", line.inHandBefore)
                put("pricingLabel", line.pricingLabel)
            })
        }
        return arr.toString()
    }

    fun parseCartLines(json: String): List<SaleCartLine> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SaleCartLine(
                    itemId = obj.optString("itemId"),
                    skuId = obj.optString("skuId"),
                    skuName = obj.optString("skuName"),
                    qty = obj.optDouble("qty", 0.0),
                    costPkr = obj.optDouble("costPkr", 0.0),
                    unitPrice = obj.optDouble("unitPrice", 0.0),
                    inHandBefore = obj.optDouble("inHandBefore", 0.0),
                    pricingLabel = obj.optString("pricingLabel", "Manual")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeShipmentPartyItems(items: List<ShipmentPartyItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("partyName", item.partyName)
                put("itemName", item.itemName)
                put("qty", item.qty)
                put("weightKg", item.weightKg)
                put("amount", item.amount)
            })
        }
        return arr.toString()
    }

    fun parseShipmentPartyItems(json: String): List<ShipmentPartyItem> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ShipmentPartyItem(
                    partyName = obj.optString("partyName"),
                    itemName = obj.optString("itemName"),
                    qty = obj.optDouble("qty", 0.0),
                    weightKg = obj.optDouble("weightKg", 0.0),
                    amount = obj.optDouble("amount", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeShipmentPayments(items: List<ShipmentPaymentEntry>): String {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(JSONObject().apply {
                put("date", p.date)
                put("amount", p.amount)
                put("method", p.method)
                put("note", p.note)
            })
        }
        return arr.toString()
    }

    fun parseShipmentPayments(json: String): List<ShipmentPaymentEntry> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ShipmentPaymentEntry(
                    date = obj.optString("date"),
                    amount = obj.optDouble("amount", 0.0),
                    method = obj.optString("method", "CASH"),
                    note = obj.optString("note")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun createBackupPayload(
        profile: WorkspaceProfileEntity?,
        employees: List<EmployeeEntity>,
        masterData: List<MasterDataEntity>,
        parties: List<PartyEntity>,
        inventory: List<InventoryEntity>,
        transactions: List<TransactionEntity>,
        shipments: List<ShipmentEntity>,
        tasks: List<ImportantTaskEntity>
    ): String {
        val root = JSONObject()
        profile?.let { p ->
            root.put("profile", JSONObject().apply {
                put("companyName", p.companyName)
                put("address", p.address)
                put("phones", p.phones)
                put("email", p.email)
                put("logoUri", p.logoUri)
                put("darkMode", p.darkMode)
                put("language", p.language)
                put("fontSize", p.fontSize)
                put("lowStockLimit", p.lowStockLimit)
                put("defaultRmbRate", p.defaultRmbRate)
            })
        }
        root.put("employees", JSONArray().apply {
            employees.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("code", e.code); put("name", e.name); put("pinHash", e.pinHash)
                    put("role", e.role); put("canEdit", e.canEdit); put("canDelete", e.canDelete)
                    put("canChat", e.canChat); put("fingerprintEnabled", e.fingerprintEnabled)
                    put("allowedScreensCsv", e.allowedScreensCsv); put("allowedReportsCsv", e.allowedReportsCsv)
                })
            }
        })
        root.put("masterData", JSONArray().apply {
            masterData.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("masterType", m.masterType); put("name", m.name)
                    put("normalizedName", m.normalizedName)
                })
            }
        })
        root.put("parties", JSONArray().apply {
            parties.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("partyType", p.partyType); put("name", p.name)
                    put("phone", p.phone); put("city", p.city); put("address", p.address)
                    put("email", p.email); put("openingBalance", p.openingBalance); put("notes", p.notes)
                })
            }
        })
        root.put("inventory", JSONArray().apply {
            inventory.forEach { it ->
                put(JSONObject().apply {
                    put("id", it.id); put("skuId", it.skuId); put("skuName", it.skuName)
                    put("category", it.category); put("subCategory", it.subCategory); put("colour", it.colour)
                    put("size", it.size); put("shape", it.shape); put("oneTp", it.oneTp); put("unit", it.unit)
                    put("batchNo", it.batchNo); put("centRmb", it.centRmb); put("pricePkr", it.pricePkr)
                    put("ferigdAmount", it.ferigdAmount); put("ferigdMode", it.ferigdMode)
                    put("rmbToPkrRate", it.rmbToPkrRate); put("costPkr", it.costPkr)
                    put("openingQty", it.openingQty); put("inHandQty", it.inHandQty)
                    put("recDate", it.recDate); put("remarks", it.remarks)
                    put("supplierName", it.supplierName); put("qrPayload", it.qrPayload)
                    put("createdByCode", it.createdByCode)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            transactions.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id); put("txType", tx.txType); put("invoiceNo", tx.invoiceNo)
                    put("partyId", tx.partyId); put("partyName", tx.partyName); put("partyPhone", tx.partyPhone)
                    put("shipmentMode", tx.shipmentMode); put("paymentMethod", tx.paymentMethod)
                    put("totalAmount", tx.totalAmount); put("paidAmount", tx.paidAmount)
                    put("balanceAmount", tx.balanceAmount); put("dispatched", tx.dispatched)
                    put("returnForInvoice", tx.returnForInvoice); put("remarks", tx.remarks)
                    put("itemsJson", tx.itemsJson); put("createdByCode", tx.createdByCode); put("txDate", tx.txDate)
                })
            }
        })
        root.put("shipments", JSONArray().apply {
            shipments.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("shipmentDate", s.shipmentDate); put("mode", s.mode)
                    put("boxes", s.boxes); put("weightKg", s.weightKg); put("detail", s.detail)
                    put("supplierName", s.supplierName); put("rate", s.rate); put("amount", s.amount)
                    put("paidAmount", s.paidAmount); put("status", s.status)
                    put("partyItemsJson", s.partyItemsJson); put("paymentsJson", s.paymentsJson)
                    put("createdByCode", s.createdByCode)
                })
            }
        })
        root.put("tasks", JSONArray().apply {
            tasks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("title", t.title); put("note", t.note)
                    put("done", t.done); put("createdByCode", t.createdByCode)
                })
            }
        })
        return root.toString()
    }
}
