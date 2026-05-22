package com.example.data.repository

import com.example.data.db.ImportLog
import com.example.data.db.ProcessingLog
import com.example.data.db.Product
import com.example.data.db.RawMaterial
import com.example.data.db.Sale
import com.example.data.db.SaleItem
import com.example.data.db.ShopDao
import com.example.data.db.WastageLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ShopRepository(private val shopDao: ShopDao) {

    val allProducts: Flow<List<Product>> = shopDao.getAllProducts()
    val allRawMaterials: Flow<List<RawMaterial>> = shopDao.getAllRawMaterials()
    val allImports: Flow<List<ImportLog>> = shopDao.getAllImports()
    val allProcessings: Flow<List<ProcessingLog>> = shopDao.getAllProcessings()
    val allSales: Flow<List<Sale>> = shopDao.getAllSales()
    val allWastages: Flow<List<WastageLog>> = shopDao.getAllWastageLogs()

    suspend fun getProductById(id: Int): Product? = shopDao.getProductById(id)

    suspend fun getRawMaterialById(id: Int): RawMaterial? = shopDao.getRawMaterialById(id)

    suspend fun insertProduct(product: Product): Long = shopDao.insertProduct(product)

    suspend fun insertRawMaterial(rawMaterial: RawMaterial): Long = shopDao.insertRawMaterial(rawMaterial)

    suspend fun setProductStock(productId: Int, stock: Int) = shopDao.setProductStock(productId, stock)

    fun getIngredientsForLog(logId: Long) = shopDao.getIngredientsForLog(logId)

    fun getSaleItemsForSale(saleId: Long) = shopDao.getSaleItemsForSale(saleId)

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
        shopDao.recordRawMaterialImport(
            name = name,
            type = type,
            quantity = quantity,
            price = price,
            hasConversion = hasConversion,
            convertedProductId = convertedProductId,
            convertedProductName = convertedProductName,
            convertedQuantity = convertedQuantity
        )
    }

    suspend fun recordProcessing(
        productId: Int,
        quantityProduced: Int,
        ingredients: List<Pair<Int, Double>>
    ) {
        shopDao.recordProcessing(productId, quantityProduced, ingredients)
    }

    suspend fun recordSale(
        items: List<Pair<Product, Int>>,
        paymentMethod: String
    ) {
        shopDao.recordSale(items, paymentMethod)
    }

    suspend fun recordWastage(
        itemType: String,
        itemId: Int,
        itemName: String,
        quantity: Double,
        reason: String
    ) {
        shopDao.recordWastage(itemType, itemId, itemName, quantity, reason)
    }

    // --- BULK DATABASE ACTIONS ---
    suspend fun getProductsList(): List<Product> = shopDao.getProductsList()
    suspend fun getRawMaterialsList(): List<RawMaterial> = shopDao.getRawMaterialsList()
    suspend fun getImportsList(): List<ImportLog> = shopDao.getImportsList()
    suspend fun getProcessingsList(): List<ProcessingLog> = shopDao.getProcessingsList()
    suspend fun getProcessingIngredients(): List<com.example.data.db.ProcessingIngredient> = shopDao.getAllProcessingIngredients()
    suspend fun getSalesList(): List<Sale> = shopDao.getSalesList()
    suspend fun getSaleItems(): List<SaleItem> = shopDao.getAllSaleItems()
    suspend fun getWastageLogsList(): List<WastageLog> = shopDao.getWastageLogsList()

    suspend fun restoreDatabase(
        products: List<Product>,
        materials: List<RawMaterial>,
        imports: List<ImportLog>,
        processings: List<ProcessingLog>,
        ingredients: List<com.example.data.db.ProcessingIngredient>,
        sales: List<Sale>,
        saleItems: List<SaleItem>,
        wastages: List<WastageLog>
    ) {
        shopDao.restoreDatabase(
            products = products,
            materials = materials,
            imports = imports,
            processings = processings,
            ingredients = ingredients,
            sales = sales,
            saleItems = saleItems,
            wastages = wastages
        )
    }

    // Prefill some baseline materials and products to demo the user requirements instantly!
    suspend fun prepopulateIfEmpty() {
    }
}
