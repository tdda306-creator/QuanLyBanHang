package com.example.data.db

import org.json.JSONArray
import org.json.JSONObject

object BackupHelper {
    private const val BOM = "\uFEFF"

    fun generateProductsCsv(products: List<Product>): String {
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã sản phẩm,Tên sản phẩm,Danh mục,Số lượng lẻ tồn kho,Giá bán lẻ (VND),Giá vốn sản xuất (VND),Tổng giá trị tồn (VND)\n")
        for (p in products) {
            val totalValue = p.stockQuantity * p.retailPrice
            sb.append("${p.id},\"${p.name.replace("\"", "\"\"")}\",\"${p.category.replace("\"", "\"\"")}\",${p.stockQuantity},${p.retailPrice},${p.costPrice},$totalValue\n")
        }
        return sb.toString()
    }

    fun generateRawMaterialsCsv(materials: List<RawMaterial>): String {
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã nguyên liệu,Tên nguyên liệu sỉ,Số lượng tồn kho,Giá vốn sỉ trung bình (VND),Tổng giá trị tồn (VND)\n")
        for (m in materials) {
            val totalValue = m.stockQuantity * m.averageCost
            sb.append("${m.id},\"${m.name.replace("\"", "\"\"")}\",${m.stockQuantity},${m.averageCost},$totalValue\n")
        }
        return sb.toString()
    }

    fun generateImportsCsv(imports: List<ImportLog>): String {
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã nhập sỉ,Tên lô hàng sỉ,Phân loại nhập,Số lượng sỉ,Tổng tiền thanh toán (VND),Có tự động quy đổi lẻ,ID SP được quy đổi,Tên SP được quy đổi,Số lượng lẻ được quy đổi,Thời gian nhập kho\n")
        for (i in imports) {
            val dateStr = sdf.format(java.util.Date(i.timestamp))
            val hasConvLabel = if (i.hasConversion) "Có" else "Không"
            val prodId = i.convertedProductId ?: ""
            val prodName = i.convertedProductName ?: ""
            val prodQty = i.convertedQuantity ?: ""
            sb.append("${i.id},\"${i.name.replace("\"", "\"\"")}\",\"${i.type}\",${i.quantity},${i.price},\"$hasConvLabel\",$prodId,\"${prodName.replace("\"", "\"\"")}\",$prodQty,\"$dateStr\"\n")
        }
        return sb.toString()
    }

    fun generateProcessingsCsv(processings: List<ProcessingLog>, ingredients: List<ProcessingIngredient>): String {
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã chế biến,ID sản phẩm lẻ,Tên sản phẩm lẻ,Số lượng đã nấu/sx,Tổng chi phí nguyên liệu (VND),Giá vốn tính toán một sản phẩm (VND),Thời gian hoàn thành,Chi tiết nguyên liệu dùng\n")
        for (p in processings) {
            val dateStr = sdf.format(java.util.Date(p.timestamp))
            val subIngs = ingredients.filter { it.processingLogId == p.id.toLong() }
            val subIngLabel = subIngs.joinToString("; ") { "${it.rawMaterialName} (${it.quantityUsed} kg/cục/chai) (Vốn: ${it.costOfQuantity} VND)" }
            sb.append("${p.id},${p.productId},\"${p.productName.replace("\"", "\"\"")}\",${p.quantityProduced},${p.totalCost},${p.costPerUnit},\"$dateStr\",\"${subIngLabel.replace("\"", "\"\"")}\"\n")
        }
        return sb.toString()
    }

    fun generateSalesCsv(sales: List<Sale>, saleItems: List<SaleItem>): String {
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã đơn bán lẻ (HD),Chi tiết các mặt hàng đã bán,Tổng doanh thu đơn hàng (VND),Phương thức thanh toán,Thời gian bán lẻ\n")
        for (s in sales) {
            val dateStr = sdf.format(java.util.Date(s.timestamp))
            val subItems = saleItems.filter { it.saleId == s.id.toLong() }
            val itemDetails = subItems.joinToString("; ") { "${it.productName} (x${it.quantity} chai/ly) (Giá: ${it.soldPrice} VND) (Vốn sỉ lẻ: ${it.costPrice} VND)" }
            sb.append("${s.id},\"${itemDetails.replace("\"", "\"\"")}\",${s.totalAmount},\"${s.paymentMethod}\",\"$dateStr\"\n")
        }
        return sb.toString()
    }

    fun generateWastagesCsv(wastages: List<WastageLog>): String {
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault())
        val sb = StringBuilder()
        sb.append(BOM)
        sb.append("Mã sự cố,Phân loại hỏng hóc,Mã mặt hàng (ID),Tên mặt hàng bị hỏng,Số lượng bị hư hại/mất,Lý do hỏng hóc,Thời gian bị sự cố\n")
        for (w in wastages) {
            val dateStr = sdf.format(java.util.Date(w.timestamp))
            sb.append("${w.id},\"${w.itemType}\",${w.itemId},\"${w.itemName.replace("\"", "\"\"")}\",${w.quantity},\"${w.reason.replace("\"", "\"\"")}\",\"$dateStr\"\n")
        }
        return sb.toString()
    }

    // --- JSON SERIALIZATION FOR COMPLETE COMPACT STATE BACKUP/RESTORE ---

    private fun productToJson(p: Product) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("retailPrice", p.retailPrice)
        put("costPrice", p.costPrice)
        put("category", p.category)
        put("imagePath", p.imagePath ?: JSONObject.NULL)
        put("stockQuantity", p.stockQuantity)
    }

    private fun jsonToProduct(obj: JSONObject) = Product(
        id = obj.optInt("id", 0),
        name = obj.getString("name"),
        retailPrice = obj.getDouble("retailPrice"),
        costPrice = obj.optDouble("costPrice", 0.0),
        category = obj.getString("category"),
        imagePath = if (obj.isNull("imagePath")) null else obj.optString("imagePath"),
        stockQuantity = obj.optInt("stockQuantity", 0)
    )

    private fun rawMaterialToJson(rm: RawMaterial) = JSONObject().apply {
        put("id", rm.id)
        put("name", rm.name)
        put("stockQuantity", rm.stockQuantity)
        put("averageCost", rm.averageCost)
    }

    private fun jsonToRawMaterial(obj: JSONObject) = RawMaterial(
        id = obj.optInt("id", 0),
        name = obj.getString("name"),
        stockQuantity = obj.optDouble("stockQuantity", 0.0),
        averageCost = obj.optDouble("averageCost", 0.0)
    )

    private fun importLogToJson(i: ImportLog) = JSONObject().apply {
        put("id", i.id)
        put("name", i.name)
        put("type", i.type)
        put("quantity", i.quantity)
        put("price", i.price)
        put("hasConversion", i.hasConversion)
        put("convertedProductId", i.convertedProductId ?: JSONObject.NULL)
        put("convertedProductName", i.convertedProductName ?: JSONObject.NULL)
        put("convertedQuantity", i.convertedQuantity ?: JSONObject.NULL)
        put("timestamp", i.timestamp)
    }

    private fun jsonToImportLog(obj: JSONObject) = ImportLog(
        id = obj.optInt("id", 0),
        name = obj.getString("name"),
        type = obj.getString("type"),
        quantity = obj.getDouble("quantity"),
        price = obj.getDouble("price"),
        hasConversion = obj.optBoolean("hasConversion", false),
        convertedProductId = if (obj.isNull("convertedProductId")) null else obj.optInt("convertedProductId"),
        convertedProductName = if (obj.isNull("convertedProductName")) null else obj.optString("convertedProductName"),
        convertedQuantity = if (obj.isNull("convertedQuantity")) null else obj.optInt("convertedQuantity"),
        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
    )

    private fun processingLogToJson(pl: ProcessingLog) = JSONObject().apply {
        put("id", pl.id)
        put("productId", pl.productId)
        put("productName", pl.productName)
        put("quantityProduced", pl.quantityProduced)
        put("totalCost", pl.totalCost)
        put("costPerUnit", pl.costPerUnit)
        put("timestamp", pl.timestamp)
    }

    private fun jsonToProcessingLog(obj: JSONObject) = ProcessingLog(
        id = obj.optInt("id", 0),
        productId = obj.getInt("productId"),
        productName = obj.getString("productName"),
        quantityProduced = obj.getInt("quantityProduced"),
        totalCost = obj.getDouble("totalCost"),
        costPerUnit = obj.getDouble("costPerUnit"),
        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
    )

    private fun processingIngredientToJson(pi: ProcessingIngredient) = JSONObject().apply {
        put("id", pi.id)
        put("processingLogId", pi.processingLogId)
        put("rawMaterialId", pi.rawMaterialId)
        put("rawMaterialName", pi.rawMaterialName)
        put("quantityUsed", pi.quantityUsed)
        put("costOfQuantity", pi.costOfQuantity)
    }

    private fun jsonToProcessingIngredient(obj: JSONObject) = ProcessingIngredient(
        id = obj.optInt("id", 0),
        processingLogId = obj.getLong("processingLogId"),
        rawMaterialId = obj.getInt("rawMaterialId"),
        rawMaterialName = obj.getString("rawMaterialName"),
        quantityUsed = obj.getDouble("quantityUsed"),
        costOfQuantity = obj.getDouble("costOfQuantity")
    )

    private fun saleToJson(s: Sale) = JSONObject().apply {
        put("id", s.id)
        put("totalAmount", s.totalAmount)
        put("paymentMethod", s.paymentMethod)
        put("timestamp", s.timestamp)
    }

    private fun jsonToSale(obj: JSONObject) = Sale(
        id = obj.optInt("id", 0),
        totalAmount = obj.getDouble("totalAmount"),
        paymentMethod = obj.getString("paymentMethod"),
        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
    )

    private fun saleItemToJson(si: SaleItem) = JSONObject().apply {
        put("id", si.id)
        put("saleId", si.saleId)
        put("productId", si.productId)
        put("productName", si.productName)
        put("quantity", si.quantity)
        put("soldPrice", si.soldPrice)
        put("costPrice", si.costPrice)
    }

    private fun jsonToSaleItem(obj: JSONObject) = SaleItem(
        id = obj.optInt("id", 0),
        saleId = obj.getLong("saleId"),
        productId = obj.getInt("productId"),
        productName = obj.getString("productName"),
        quantity = obj.getInt("quantity"),
        soldPrice = obj.getDouble("soldPrice"),
        costPrice = obj.optDouble("costPrice", 0.0)
    )

    private fun wastageLogToJson(wl: WastageLog) = JSONObject().apply {
        put("id", wl.id)
        put("itemType", wl.itemType)
        put("itemId", wl.itemId)
        put("itemName", wl.itemName)
        put("quantity", wl.quantity)
        put("reason", wl.reason)
        put("timestamp", wl.timestamp)
    }

    private fun jsonToWastageLog(obj: JSONObject) = WastageLog(
        id = obj.optInt("id", 0),
        itemType = obj.getString("itemType"),
        itemId = obj.getInt("itemId"),
        itemName = obj.getString("itemName"),
        quantity = obj.getDouble("quantity"),
        reason = obj.getString("reason"),
        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
    )

    fun exportDatabaseToJson(
        products: List<Product>,
        materials: List<RawMaterial>,
        imports: List<ImportLog>,
        processings: List<ProcessingLog>,
        ingredients: List<ProcessingIngredient>,
        sales: List<Sale>,
        saleItems: List<SaleItem>,
        wastages: List<WastageLog>
    ): String {
        val master = JSONObject()
        
        val productArr = JSONArray()
        products.forEach { productArr.put(productToJson(it)) }
        master.put("products", productArr)
        
        val materialArr = JSONArray()
        materials.forEach { materialArr.put(rawMaterialToJson(it)) }
        master.put("raw_materials", materialArr)
        
        val importArr = JSONArray()
        imports.forEach { importArr.put(importLogToJson(it)) }
        master.put("import_logs", importArr)
        
        val processingArr = JSONArray()
        processings.forEach { processingArr.put(processingLogToJson(it)) }
        master.put("processing_logs", processingArr)
        
        val ingredientArr = JSONArray()
        ingredients.forEach { ingredientArr.put(processingIngredientToJson(it)) }
        master.put("processing_ingredients", ingredientArr)
        
        val saleArr = JSONArray()
        sales.forEach { saleArr.put(saleToJson(it)) }
        master.put("sales", saleArr)
        
        val saleItemArr = JSONArray()
        saleItems.forEach { saleItemArr.put(saleItemToJson(it)) }
        master.put("sale_items", saleItemArr)
        
        val wastageArr = JSONArray()
        wastages.forEach { wastageArr.put(wastageLogToJson(it)) }
        master.put("wastage_logs", wastageArr)
        
        return master.toString(2)
    }

    fun parseBackupJson(jsonStr: String): ParsedBackup {
        val master = JSONObject(jsonStr)
        
        val products = ArrayList<Product>()
        val productArr = master.optJSONArray("products")
        if (productArr != null) {
            for (i in 0 until productArr.length()) {
                products.add(jsonToProduct(productArr.getJSONObject(i)))
            }
        }
        
        val mList = ArrayList<RawMaterial>()
        val mArr = master.optJSONArray("raw_materials")
        if (mArr != null) {
            for (i in 0 until mArr.length()) {
                mList.add(jsonToRawMaterial(mArr.getJSONObject(i)))
            }
        }
        
        val iList = ArrayList<ImportLog>()
        val iArr = master.optJSONArray("import_logs")
        if (iArr != null) {
            for (i in 0 until iArr.length()) {
                iList.add(jsonToImportLog(iArr.getJSONObject(i)))
            }
        }
        
        val pList = ArrayList<ProcessingLog>()
        val pArr = master.optJSONArray("processing_logs")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                pList.add(jsonToProcessingLog(pArr.getJSONObject(i)))
            }
        }
        
        val ingList = ArrayList<ProcessingIngredient>()
        val ingArr = master.optJSONArray("processing_ingredients")
        if (ingArr != null) {
            for (i in 0 until ingArr.length()) {
                ingList.add(jsonToProcessingIngredient(ingArr.getJSONObject(i)))
            }
        }
        
        val sList = ArrayList<Sale>()
        val sArr = master.optJSONArray("sales")
        if (sArr != null) {
            for (i in 0 until sArr.length()) {
                sList.add(jsonToSale(sArr.getJSONObject(i)))
            }
        }
        
        val siList = ArrayList<SaleItem>()
        val siArr = master.optJSONArray("sale_items")
        if (siArr != null) {
            for (i in 0 until siArr.length()) {
                siList.add(jsonToSaleItem(siArr.getJSONObject(i)))
            }
        }
        
        val wList = ArrayList<WastageLog>()
        val wArr = master.optJSONArray("wastage_logs")
        if (wArr != null) {
            for (i in 0 until wArr.length()) {
                wList.add(jsonToWastageLog(wArr.getJSONObject(i)))
            }
        }
        
        return ParsedBackup(products, mList, iList, pList, ingList, sList, siList, wList)
    }

    data class ParsedBackup(
        val products: List<Product>,
        val materials: List<RawMaterial>,
        val imports: List<ImportLog>,
        val processings: List<ProcessingLog>,
        val ingredients: List<ProcessingIngredient>,
        val sales: List<Sale>,
        val saleItems: List<SaleItem>,
        val wastages: List<WastageLog>
    )

    fun zipExcelReports(
        cacheDir: java.io.File,
        productsCsv: String,
        materialsCsv: String,
        importsCsv: String,
        processingsCsv: String,
        salesCsv: String,
        wastagesCsv: String
    ): java.io.File {
        val zipFile = java.io.File(cacheDir, "Bao_Cao_Excel_Cua_Hang_${System.currentTimeMillis()}.zip")
        java.util.zip.ZipOutputStream(java.io.FileOutputStream(zipFile)).use { zos ->
            addZipEntry(zos, "1_Danh_Sach_San_Pham.csv", productsCsv)
            addZipEntry(zos, "2_Danh_Sach_Nguyen_Lieu.csv", materialsCsv)
            addZipEntry(zos, "3_Lich_Su_Nhap_Kho.csv", importsCsv)
            addZipEntry(zos, "4_Lich_Su_Che_Bien.csv", processingsCsv)
            addZipEntry(zos, "5_Lich_Su_Ban_Hang.csv", salesCsv)
            addZipEntry(zos, "6_Lich_Su_Hao_Hut.csv", wastagesCsv)
        }
        return zipFile
    }

    private fun addZipEntry(zos: java.util.zip.ZipOutputStream, fileName: String, content: String) {
        val entry = java.util.zip.ZipEntry(fileName)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
