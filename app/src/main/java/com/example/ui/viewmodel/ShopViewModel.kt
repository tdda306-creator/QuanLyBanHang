package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ImportLog
import com.example.data.db.ProcessingLog
import com.example.data.db.Product
import com.example.data.db.RawMaterial
import com.example.data.db.Sale
import com.example.data.db.WastageLog
import com.example.data.repository.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed class AppScreen {
    object Home : AppScreen()
    object ImportMain : AppScreen()
    object ImportRawMaterial : AppScreen()
    object ProcessMaterial : AppScreen()
    object AddNewProduct : AppScreen()
    object Sales : AppScreen()
    object Statistics : AppScreen()
    object Wastage : AppScreen()
}

class ShopViewModel(
    application: Application,
    private val repository: ShopRepository
) : AndroidViewModel(application) {

    // Current Navigation Screen
    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    // Navigation Stack for going back
    private val navigationStack = mutableListOf<AppScreen>()

    fun navigateTo(screen: AppScreen) {
        navigationStack.add(_currentScreen.value)
        _currentScreen.value = screen
    }

    fun navigateBack() {
        if (navigationStack.isNotEmpty()) {
            _currentScreen.value = navigationStack.removeAt(navigationStack.size - 1)
        } else {
            _currentScreen.value = AppScreen.Home
        }
    }

    // Data Flows from Database
    val products: StateFlow<List<Product>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawMaterials: StateFlow<List<RawMaterial>> = repository.allRawMaterials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val imports: StateFlow<List<ImportLog>> = repository.allImports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val processings: StateFlow<List<ProcessingLog>> = repository.allProcessings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales: StateFlow<List<Sale>> = repository.allSales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wastages: StateFlow<List<WastageLog>> = repository.allWastages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Cart management
    // Keep track of Pair<Product, Int> (Int is qty)
    private val _cart = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val cart: StateFlow<Map<Int, Int>> = _cart.asStateFlow()

    fun addToCart(product: Product) {
        val currentMap = _cart.value.toMutableMap()
        val currentQty = currentMap[product.id] ?: 0
        if (currentQty < product.stockQuantity) {
            currentMap[product.id] = currentQty + 1
            _cart.value = currentMap
        }
    }

    fun removeFromCart(productId: Int) {
        val currentMap = _cart.value.toMutableMap()
        val currentQty = currentMap[productId] ?: 0
        if (currentQty > 1) {
            currentMap[productId] = currentQty - 1
        } else {
            currentMap.remove(productId)
        }
        _cart.value = currentMap
    }

    fun updateCartQty(productId: Int, newQty: Int) {
        val currentMap = _cart.value.toMutableMap()
        if (newQty <= 0) {
            currentMap.remove(productId)
        } else {
            currentMap[productId] = newQty
        }
        _cart.value = currentMap
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    init {
        viewModelScope.launch {
            repository.prepopulateIfEmpty()
        }
    }

    // ACTION: Add New Product Form Screen
    fun addNewProduct(name: String, retailPrice: Double, category: String, imagePath: String? = null) {
        viewModelScope.launch {
            repository.insertProduct(
                Product(
                    name = name,
                    retailPrice = retailPrice,
                    category = category,
                    imagePath = imagePath,
                    stockQuantity = 0
                )
            )
        }
    }

    // ACTION: Import Raw / Wholesales
    fun importGoods(
        name: String,
        type: String, // "Nguyên liệu cần chế biến" or "Đã chế biến sẵn"
        quantity: Double,
        price: Double,
        hasConversion: Boolean,
        convertedProductId: Int?,
        convertedProductName: String?,
        convertedQuantity: Int?
    ) {
        viewModelScope.launch {
            repository.recordRawMaterialImport(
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
    }

    // ACTION: Process Material to Retail Product
    fun processMaterials(
        productId: Int,
        quantityProduced: Int,
        ingredients: List<Pair<Int, Double>> // Pair<RawMaterialId, QuantityUsed>
    ) {
        viewModelScope.launch {
            repository.recordProcessing(productId, quantityProduced, ingredients)
        }
    }

    // ACTION: Record Wastage
    fun recordWastage(
        itemType: String,
        itemId: Int,
        itemName: String,
        quantity: Double,
        reason: String
    ) {
        viewModelScope.launch {
            repository.recordWastage(itemType, itemId, itemName, quantity, reason)
        }
    }

    // ACTION: Checkout current Cart
    // Allows custom checkout item quantities and custom sell prices at execution
    fun checkoutCart(
        paymentMethod: String,
        customPrices: Map<Int, Double> = emptyMap(), // productId -> custom price
        customQuantities: Map<Int, Int> = emptyMap()  // productId -> custom qty
    ) {
        val finalCart = customQuantities.ifEmpty { _cart.value }
        if (finalCart.isEmpty()) return

        viewModelScope.launch {
            val allProdList = products.value
            val itemsToSell = finalCart.mapNotNull { (prodId, qty) ->
                val prod = allProdList.find { it.id == prodId }
                if (prod != null) {
                    val finalPrice = customPrices[prodId] ?: prod.retailPrice
                    val finalProd = prod.copy(retailPrice = finalPrice)
                    Pair(finalProd, qty)
                } else {
                    null
                }
            }

            repository.recordSale(itemsToSell, paymentMethod)
            clearCart()
            navigateTo(AppScreen.Home) // go back home or success screen
        }
    }

    fun getSaleItemsForSale(saleId: Long): kotlinx.coroutines.flow.Flow<List<com.example.data.db.SaleItem>> {
        return repository.getSaleItemsForSale(saleId)
    }

    // Statistical timeframe filtering
    // Period choices: "Ngày" (Today), "Tuần" (This Week), "Tùy chọn" (Custom)
    private val _statsPeriod = MutableStateFlow("Ngày")
    val statsPeriod: StateFlow<String> = _statsPeriod.asStateFlow()

    private val _customFromDate = MutableStateFlow<Long>(getStartOfToday())
    val customFromDate: StateFlow<Long> = _customFromDate.asStateFlow()

    private val _customToDate = MutableStateFlow<Long>(getEndOfToday())
    val customToDate: StateFlow<Long> = _customToDate.asStateFlow()

    fun setStatsPeriod(period: String) {
        _statsPeriod.value = period
    }

    fun setCustomDateRange(from: Long, to: Long) {
        _customFromDate.value = from
        _customToDate.value = to
    }

    fun getStartOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getEndOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun getStartOfThisWeek(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // Helper to calculate statistics based on flows and current filters
    fun calculateStatistics(
        importsList: List<ImportLog>,
        salesList: List<Sale>
    ): StatsReport {
        val now = System.currentTimeMillis()
        val start: Long
        val end: Long

        when (_statsPeriod.value) {
            "Ngày" -> {
                start = getStartOfToday()
                end = getEndOfToday()
            }
            "Tuần" -> {
                start = getStartOfThisWeek()
                end = getEndOfToday()
            }
            else -> {
                start = _customFromDate.value
                end = _customToDate.value
            }
        }

        // Filter imports in range (Expenses)
        val rangeImports = importsList.filter { it.timestamp in start..end }
        val totalExpenses = rangeImports.sumOf { it.price }

        // Filter sales in range (Revenue)
        val rangeSales = salesList.filter { it.timestamp in start..end }
        val totalRevenue = rangeSales.sumOf { it.totalAmount }

        val netProfit = totalRevenue - totalExpenses

        return StatsReport(
            totalRevenue = totalRevenue,
            totalExpenses = totalExpenses,
            netProfit = netProfit,
            filteredImports = rangeImports,
            filteredSales = rangeSales
        )
    }

    // --- VIEWMODEL EXCEL BACKUP & DB RESTORE ACTIONS ---
    fun generateExcelZipBackup(cacheDir: java.io.File, onSuccess: (java.io.File) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val products = repository.getProductsList()
                val materials = repository.getRawMaterialsList()
                val imports = repository.getImportsList()
                val processings = repository.getProcessingsList()
                val ingredients = repository.getProcessingIngredients()
                val sales = repository.getSalesList()
                val saleItems = repository.getSaleItems()
                val wastages = repository.getWastageLogsList()

                val productsCsv = com.example.data.db.BackupHelper.generateProductsCsv(products)
                val mCsv = com.example.data.db.BackupHelper.generateRawMaterialsCsv(materials)
                val iCsv = com.example.data.db.BackupHelper.generateImportsCsv(imports)
                val pCsv = com.example.data.db.BackupHelper.generateProcessingsCsv(processings, ingredients)
                val sCsv = com.example.data.db.BackupHelper.generateSalesCsv(sales, saleItems)
                val wCsv = com.example.data.db.BackupHelper.generateWastagesCsv(wastages)

                val zipFile = com.example.data.db.BackupHelper.zipExcelReports(
                    cacheDir = cacheDir,
                    productsCsv = productsCsv,
                    materialsCsv = mCsv,
                    importsCsv = iCsv,
                    processingsCsv = pCsv,
                    salesCsv = sCsv,
                    wastagesCsv = wCsv
                )
                onSuccess(zipFile)
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Lỗi xuất báo cáo Excel")
            }
        }
    }

    fun generateFullJsonBackup(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val products = repository.getProductsList()
                val materials = repository.getRawMaterialsList()
                val imports = repository.getImportsList()
                val processings = repository.getProcessingsList()
                val ingredients = repository.getProcessingIngredients()
                val sales = repository.getSalesList()
                val saleItems = repository.getSaleItems()
                val wastages = repository.getWastageLogsList()

                val jsonStr = com.example.data.db.BackupHelper.exportDatabaseToJson(
                    products = products,
                    materials = materials,
                    imports = imports,
                    processings = processings,
                    ingredients = ingredients,
                    sales = sales,
                    saleItems = saleItems,
                    wastages = wastages
                )
                onSuccess(jsonStr)
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Lỗi xuất file backup")
            }
        }
    }

    fun restoreFullJsonBackup(jsonStr: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val parsed = com.example.data.db.BackupHelper.parseBackupJson(jsonStr)
                repository.restoreDatabase(
                    products = parsed.products,
                    materials = parsed.materials,
                    imports = parsed.imports,
                    processings = parsed.processings,
                    ingredients = parsed.ingredients,
                    sales = parsed.sales,
                    saleItems = parsed.saleItems,
                    wastages = parsed.wastages
                )
                onSuccess()
            } catch (e: java.lang.Exception) {
                onError(e.localizedMessage ?: "File backup bị hỏng hoặc lỗi định dạng")
            }
        }
    }
}

data class StatsReport(
    val totalRevenue: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val filteredImports: List<ImportLog>,
    val filteredSales: List<Sale>
)
