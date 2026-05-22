package com.example.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

// --- ENTITIES ---

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val retailPrice: Double,
    val costPrice: Double = 0.0,
    val category: String,
    val imagePath: String? = null,
    val stockQuantity: Int = 0
)

@Entity(tableName = "raw_materials")
data class RawMaterial(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val stockQuantity: Double = 0.0,
    val averageCost: Double = 0.0
)

@Entity(tableName = "import_logs")
data class ImportLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val type: String, // "Nguyên liệu cần chế biến" OR "Đã chế biến sẵn"
    val quantity: Double,
    val price: Double,
    val hasConversion: Boolean = false,
    val convertedProductId: Int? = null,
    val convertedProductName: String? = null,
    val convertedQuantity: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "processing_logs")
data class ProcessingLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int,
    val productName: String,
    val quantityProduced: Int,
    val totalCost: Double,
    val costPerUnit: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "processing_ingredients")
data class ProcessingIngredient(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val processingLogId: Long,
    val rawMaterialId: Int,
    val rawMaterialName: String,
    val quantityUsed: Double,
    val costOfQuantity: Double
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val totalAmount: Double,
    val paymentMethod: String, // "Chuyển khoản" OR "Tiền mặt"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val saleId: Long,
    val productId: Int,
    val productName: String,
    val quantity: Int,
    val soldPrice: Double,
    val costPrice: Double
)

@Entity(tableName = "wastage_logs")
data class WastageLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemType: String, // "Nguyên liệu" OR "Sản phẩm"
    val itemId: Int,
    val itemName: String,
    val quantity: Double,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

// --- DAO ---

@Dao
interface ShopDao {

    // Products
    @Query("SELECT * FROM products ORDER BY id DESC")
    fun getAllProducts(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: Int): Product?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: Product): Long

    @Query("UPDATE products SET stockQuantity = stockQuantity + :amount WHERE id = :productId")
    suspend fun updateProductStock(productId: Int, amount: Int)

    @Query("UPDATE products SET stockQuantity = :stock WHERE id = :productId")
    suspend fun setProductStock(productId: Int, stock: Int)

    // Raw Materials
    @Query("SELECT * FROM raw_materials ORDER BY id DESC")
    fun getAllRawMaterials(): Flow<List<RawMaterial>>

    @Query("SELECT * FROM raw_materials WHERE id = :id LIMIT 1")
    suspend fun getRawMaterialById(id: Int): RawMaterial?

    @Query("SELECT * FROM raw_materials WHERE name = :name LIMIT 1")
    suspend fun getRawMaterialByName(name: String): RawMaterial?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawMaterial(rawMaterial: RawMaterial): Long

    @Query("UPDATE raw_materials SET stockQuantity = stockQuantity + :amount WHERE id = :id")
    suspend fun updateRawMaterialStock(id: Int, amount: Double)

    // Imports
    @Query("SELECT * FROM import_logs ORDER BY timestamp DESC")
    fun getAllImports(): Flow<List<ImportLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportLog(importLog: ImportLog): Long

    // Processings
    @Query("SELECT * FROM processing_logs ORDER BY timestamp DESC")
    fun getAllProcessings(): Flow<List<ProcessingLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProcessingLog(processingLog: ProcessingLog): Long

    // Ingredients
    @Query("SELECT * FROM processing_ingredients WHERE processingLogId = :logId")
    fun getIngredientsForLog(logId: Long): Flow<List<ProcessingIngredient>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProcessingIngredient(ingredient: ProcessingIngredient): Long

    // Sales
    @Query("SELECT * FROM sales ORDER BY timestamp DESC")
    fun getAllSales(): Flow<List<Sale>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: Sale): Long

    // Sale Items
    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    fun getSaleItemsForSale(saleId: Long): Flow<List<SaleItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItem(saleItem: SaleItem): Long

    // Transactions API for compound operations
    @Transaction
    suspend fun recordRawMaterialImport(
        name: String,
        type: String,
        quantity: Double,
        price: Double,
        hasConversion: Boolean,
        convertedProductId: Int?,
        convertedProductName: String?,
        convertedQuantity: Int?
    ) {
        // 1. Add log
        val log = ImportLog(
            name = name,
            type = type,
            quantity = quantity,
            price = price,
            hasConversion = hasConversion,
            convertedProductId = convertedProductId,
            convertedProductName = convertedProductName,
            convertedQuantity = convertedQuantity
        )
        insertImportLog(log)

        if (type == "Đã chế biến sẵn" && hasConversion && convertedProductId != null && convertedQuantity != null) {
            // Processed ready: convert to retail product
            val costPerUnit = price / convertedQuantity
            val existingProduct = getProductById(convertedProductId)
            if (existingProduct != null) {
                // To keep the calculated cost price correct, we can update costPrice
                // or average costPrice. Let's update stock and cost price
                val newStock = existingProduct.stockQuantity + convertedQuantity
                // Running cost average:
                val currentTotalValue = existingProduct.stockQuantity * existingProduct.costPrice
                val importedValue = price
                val freshCostPrice = if (newStock > 0) (currentTotalValue + importedValue) / newStock else costPerUnit

                val updatedProduct = existingProduct.copy(
                    stockQuantity = newStock,
                    costPrice = freshCostPrice
                )
                insertProduct(updatedProduct)
            }
        } else {
            // Raw material needing processing: save to raw materials inventory
            val existingRaw = getRawMaterialByName(name)
            if (existingRaw != null) {
                val newQty = existingRaw.stockQuantity + quantity
                // Running cost average:
                val currentTotalValue = existingRaw.stockQuantity * existingRaw.averageCost
                val importedValue = price
                val freshCost = if (newQty > 0) (currentTotalValue + importedValue) / newQty else (price / quantity)

                val updatedRaw = existingRaw.copy(
                    stockQuantity = newQty,
                    averageCost = freshCost
                )
                insertRawMaterial(updatedRaw)
            } else {
                val raw = RawMaterial(
                    name = name,
                    stockQuantity = quantity,
                    averageCost = price / quantity
                )
                insertRawMaterial(raw)
            }
        }
    }

    @Transaction
    suspend fun recordProcessing(
        productId: Int,
        quantityProduced: Int,
        ingredients: List<Pair<Int, Double>> // Pair<RawMaterialId, QuantityUsed>
    ) {
        val product = getProductById(productId) ?: return

        // 1. Calculate total cost based on raw items
        var totalCost = 0.0
        val usedIngredients = ArrayList<ProcessingIngredient>()

        for ((rawId, qtyUsed) in ingredients) {
            val raw = getRawMaterialById(rawId)
            if (raw != null) {
                val cost = raw.averageCost * qtyUsed
                totalCost += cost

                // Deduct stock of raw material
                val newStock = (raw.stockQuantity - qtyUsed).coerceAtLeast(0.0)
                insertRawMaterial(raw.copy(stockQuantity = newStock))

                usedIngredients.add(
                    ProcessingIngredient(
                        processingLogId = 0, // setup later
                        rawMaterialId = raw.id,
                        rawMaterialName = raw.name,
                        quantityUsed = qtyUsed,
                        costOfQuantity = cost
                    )
                )
            }
        }

        val costPerUnit = if (quantityProduced > 0) totalCost / quantityProduced else 0.0

        // 2. Insert Processing Log
        val logId = insertProcessingLog(
            ProcessingLog(
                productId = productId,
                productName = product.name,
                quantityProduced = quantityProduced,
                totalCost = totalCost,
                costPerUnit = costPerUnit
            )
        )

        // 3. Save used ingredients
        for (ing in usedIngredients) {
            insertProcessingIngredient(ing.copy(processingLogId = logId))
        }

        // 4. Update Product Stock and Cost Price
        val existingStock = product.stockQuantity
        val newStock = existingStock + quantityProduced
        val currentTotalValue = existingStock * product.costPrice
        val addedValue = totalCost
        val freshCostPrice = if (newStock > 0) (currentTotalValue + addedValue) / newStock else costPerUnit

        val updatedProduct = product.copy(
            stockQuantity = newStock,
            costPrice = freshCostPrice
        )
        insertProduct(updatedProduct)
    }

    @Transaction
    suspend fun recordSale(
        items: List<Pair<Product, Int>>, // Pair<Product, QuantitySold>
        paymentMethod: String
    ) {
        var totalAmount = 0.0
        val saleItemsToSave = ArrayList<SaleItem>()

        for ((prod, qty) in items) {
            val currentProduct = getProductById(prod.id) ?: prod
            val amount = prod.retailPrice * qty
            totalAmount += amount

            // Deduct product stock
            val newStock = (currentProduct.stockQuantity - qty).coerceAtLeast(0)
            insertProduct(currentProduct.copy(stockQuantity = newStock))

            saleItemsToSave.add(
                SaleItem(
                    saleId = 0, // setup later
                    productId = currentProduct.id,
                    productName = currentProduct.name,
                    quantity = qty,
                    soldPrice = prod.retailPrice,
                    costPrice = currentProduct.costPrice
                )
            )
        }

        // Save Sale
        val saleId = insertSale(
            Sale(
                totalAmount = totalAmount,
                paymentMethod = paymentMethod
            )
        )

        // Save Sale Items
        for (item in saleItemsToSave) {
            insertSaleItem(item.copy(saleId = saleId))
        }
    }

    // Wastage Logs
    @Query("SELECT * FROM wastage_logs ORDER BY timestamp DESC")
    fun getAllWastageLogs(): Flow<List<WastageLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWastageLog(wastageLog: WastageLog): Long

    @Transaction
    suspend fun recordWastage(
        itemType: String,
        itemId: Int,
        itemName: String,
        quantity: Double,
        reason: String
    ) {
        val log = WastageLog(
            itemType = itemType,
            itemId = itemId,
            itemName = itemName,
            quantity = quantity,
            reason = reason
        )
        insertWastageLog(log)

        if (itemType == "Sản phẩm") {
            val product = getProductById(itemId)
            if (product != null) {
                val newStock = (product.stockQuantity - quantity.toInt()).coerceAtLeast(0)
                insertProduct(product.copy(stockQuantity = newStock))
            }
        } else {
            val material = getRawMaterialById(itemId)
            if (material != null) {
                val newStock = (material.stockQuantity - quantity).coerceAtLeast(0.0)
                insertRawMaterial(material.copy(stockQuantity = newStock))
            }
        }
    }

    // --- BULK BACKUP & RESTORE DB QUERIES ---
    @Query("SELECT * FROM processing_ingredients")
    suspend fun getAllProcessingIngredients(): List<ProcessingIngredient>

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItems(): List<SaleItem>

    @Query("SELECT * FROM products")
    suspend fun getProductsList(): List<Product>

    @Query("SELECT * FROM raw_materials")
    suspend fun getRawMaterialsList(): List<RawMaterial>

    @Query("SELECT * FROM import_logs")
    suspend fun getImportsList(): List<ImportLog>

    @Query("SELECT * FROM processing_logs")
    suspend fun getProcessingsList(): List<ProcessingLog>

    @Query("SELECT * FROM sales")
    suspend fun getSalesList(): List<Sale>

    @Query("SELECT * FROM wastage_logs")
    suspend fun getWastageLogsList(): List<WastageLog>

    @Query("DELETE FROM products")
    suspend fun clearProducts()

    @Query("DELETE FROM raw_materials")
    suspend fun clearRawMaterials()

    @Query("DELETE FROM import_logs")
    suspend fun clearImports()

    @Query("DELETE FROM processing_logs")
    suspend fun clearProcessings()

    @Query("DELETE FROM processing_ingredients")
    suspend fun clearProcessingIngredients()

    @Query("DELETE FROM sales")
    suspend fun clearSales()

    @Query("DELETE FROM sale_items")
    suspend fun clearSaleItems()

    @Query("DELETE FROM wastage_logs")
    suspend fun clearWastages()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(list: List<Product>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawMaterials(list: List<RawMaterial>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImports(list: List<ImportLog>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProcessings(list: List<ProcessingLog>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProcessingIngredients(list: List<ProcessingIngredient>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(list: List<Sale>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(list: List<SaleItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWastages(list: List<WastageLog>)

    @Transaction
    suspend fun restoreDatabase(
        products: List<Product>,
        materials: List<RawMaterial>,
        imports: List<ImportLog>,
        processings: List<ProcessingLog>,
        ingredients: List<ProcessingIngredient>,
        sales: List<Sale>,
        saleItems: List<SaleItem>,
        wastages: List<WastageLog>
    ) {
        clearProducts()
        clearRawMaterials()
        clearImports()
        clearProcessings()
        clearProcessingIngredients()
        clearSales()
        clearSaleItems()
        clearWastages()

        if (products.isNotEmpty()) insertProducts(products)
        if (materials.isNotEmpty()) insertRawMaterials(materials)
        if (imports.isNotEmpty()) insertImports(imports)
        if (processings.isNotEmpty()) insertProcessings(processings)
        if (ingredients.isNotEmpty()) insertProcessingIngredients(ingredients)
        if (sales.isNotEmpty()) insertSales(sales)
        if (saleItems.isNotEmpty()) insertSaleItems(saleItems)
        if (wastages.isNotEmpty()) insertWastages(wastages)
    }
}

// --- DATABASE ---

@Database(
    entities = [
        Product::class,
        RawMaterial::class,
        ImportLog::class,
        ProcessingLog::class,
        ProcessingIngredient::class,
        Sale::class,
        SaleItem::class,
        WastageLog::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ShopDatabase : RoomDatabase() {
    abstract fun shopDao(): ShopDao
}
