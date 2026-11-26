package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.Party
import com.example.data.model.PartyType
import com.example.data.model.Product
import com.example.data.model.StockTransaction
import com.example.data.model.Store
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class InventoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Real-time Observation Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logStreamError(error, OperationType.GET, path, userId); throw error }
        )
    }

    fun observeStores(userId: String): Flow<List<Store>> = flow {
        val path = "users/$userId/stores"
        emitAll(
            userDoc(userId).collection("stores")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Store::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<Store> { it.primaryStore }.thenBy { it.name.lowercase() })
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val path = "users/$userId/products"
        emitAll(
            userDoc(userId).collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeTransactions(userId: String): Flow<List<StockTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StockTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeParties(userId: String): Flow<List<Party>> = flow {
        val path = "users/$userId/parties"
        emitAll(
            userDoc(userId).collection("parties")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Party::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val path = "users/$userId/expenses"
        emitAll(
            userDoc(userId).collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logStreamError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Profile & Store Initialization / Mutations ---

    suspend fun ensureBootstrapSetup(defaultBusinessName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val profileSnap = userDoc(uid).get().await()
            val storesSnap = userDoc(uid).collection("stores").limit(1).get().await()

            if (!profileSnap.exists() || storesSnap.isEmpty) {
                val batch = db.batch()
                if (!profileSnap.exists()) {
                    val cleanName = defaultBusinessName.trim().ifBlank { "My Inventory Store" }.take(80)
                    batch.set(
                        userDoc(uid),
                        mapOf(
                            "userId" to uid,
                            "businessName" to cleanName,
                            "currencySymbol" to "$",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (storesSnap.isEmpty) {
                    val storeRef = userDoc(uid).collection("stores").document("main_warehouse")
                    batch.set(
                        storeRef,
                        mapOf(
                            "userId" to uid,
                            "name" to "Main Warehouse",
                            "location" to "Primary Location",
                            "primaryStore" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessProfile(businessName: String, currencySymbol: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = businessName.trim()
            val cleanCurrency = currencySymbol.trim()
            require(cleanName.length in 1..80) { "Business name must be 1–80 characters." }
            require(cleanCurrency.length in 1..8) { "Currency symbol must be 1–8 characters." }

            userDoc(uid).update(
                mapOf(
                    "businessName" to cleanName,
                    "currencySymbol" to cleanCurrency,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStore(
        storeId: String?,
        name: String,
        location: String,
        primaryStore: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stores"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanLocation = location.trim()
            require(cleanName.length in 1..80) { "Store name must be 1–80 characters." }
            require(cleanLocation.length <= 160) { "Location must be 160 characters or fewer." }

            val storesCol = userDoc(uid).collection("stores")
            val targetRef = if (storeId.isNullOrBlank()) storesCol.document() else storesCol.document(storeId)
            docPath = targetRef.path

            val batch = db.batch()
            if (primaryStore) {
                val existingStores = storesCol.get().await()
                existingStores.documents.forEach { doc ->
                    if (doc.id != targetRef.id && doc.getBoolean("primaryStore") == true) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "primaryStore" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            if (storeId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "location" to cleanLocation.ifBlank { null },
                    "primaryStore" to primaryStore,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(targetRef, payload)
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "location" to cleanLocation,
                    "primaryStore" to primaryStore,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(targetRef, updateMap)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (storeId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStore(storeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stores/$storeId"
        return try {
            val uid = requireUserId()
            require(storeId.isNotBlank()) { "Store ID cannot be blank." }
            val ref = userDoc(uid).collection("stores").document(storeId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Product Catalog Mutations ---

    suspend fun saveProduct(
        productId: String?,
        name: String,
        sku: String,
        category: String,
        store: Store,
        unit: String,
        quantity: Double,
        minStockAlert: Double,
        costPrice: Double,
        sellPrice: Double,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanSku = sku.trim()
            val cleanCategory = category.trim().ifBlank { "General" }
            val cleanUnit = unit.trim().ifBlank { "pcs" }
            val cleanNotes = notes.trim()

            require(cleanName.length in 1..100) { "Product name must be 1–100 characters." }
            require(cleanSku.length <= 60) { "SKU/Barcode must be 60 characters or fewer." }
            require(cleanCategory.length in 1..50) { "Category must be 1–50 characters." }
            require(store.id.isNotBlank() && store.name.isNotBlank()) { "Please select a valid store." }
            require(cleanUnit.length in 1..20) { "Unit must be 1–20 characters." }
            require(quantity >= 0.0) { "Quantity cannot be negative." }
            require(minStockAlert >= 0.0) { "Low-stock alert threshold cannot be negative." }
            require(costPrice >= 0.0) { "Cost price cannot be negative." }
            require(sellPrice >= 0.0) { "Sell price cannot be negative." }
            require(cleanNotes.length <= 300) { "Notes must be 300 characters or fewer." }

            val col = userDoc(uid).collection("products")
            val ref = if (productId.isNullOrBlank()) col.document() else col.document(productId)
            docPath = ref.path

            if (productId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "sku" to cleanSku.ifBlank { null },
                    "category" to cleanCategory,
                    "storeId" to store.id,
                    "storeName" to store.name.take(80),
                    "unit" to cleanUnit,
                    "quantity" to quantity,
                    "minStockAlert" to minStockAlert,
                    "costPrice" to costPrice,
                    "sellPrice" to sellPrice,
                    "notes" to cleanNotes.ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to cleanName,
                    "sku" to cleanSku,
                    "category" to cleanCategory,
                    "storeId" to store.id,
                    "storeName" to store.name.take(80),
                    "unit" to cleanUnit,
                    "quantity" to quantity,
                    "minStockAlert" to minStockAlert,
                    "costPrice" to costPrice,
                    "sellPrice" to sellPrice,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (productId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID cannot be blank." }
            val ref = userDoc(uid).collection("products").document(productId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Stock Movements (Sales, Purchases, Adjustments, Transfers) ---

    suspend fun adjustProductStock(
        product: Product,
        delta: Double,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Invalid product." }
            require(delta != 0.0) { "Adjustment quantity must be non-zero." }
            val newQty = product.quantity + delta
            require(newQty >= 0.0) { "Stock cannot drop below zero." }

            val txType = if (delta > 0) TransactionType.ADJUSTMENT_IN else TransactionType.ADJUSTMENT_OUT
            val absQty = kotlin.math.abs(delta)
            val unitPrice = if (delta > 0) product.costPrice else product.sellPrice
            val total = absQty * unitPrice

            val prodRef = userDoc(uid).collection("products").document(product.id)
            val txRef = userDoc(uid).collection("transactions").document()
            docPath = txRef.path

            val txPayload = mapOf(
                "userId" to uid,
                "type" to txType.name,
                "productId" to product.id,
                "productName" to product.name.take(100),
                "storeId" to product.storeId,
                "storeName" to product.storeName.take(80),
                "quantity" to absQty,
                "unitPrice" to unitPrice,
                "discount" to 0.0,
                "totalAmount" to total,
                "paidAmount" to total,
                "costPriceAtSale" to product.costPrice,
                "notes" to notes.trim().take(300).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.update(
                prodRef,
                mapOf(
                    "quantity" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(txRef, txPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordSaleOrPurchase(
        type: TransactionType,
        product: Product,
        quantity: Double,
        unitPrice: Double,
        discount: Double,
        paidAmount: Double,
        party: Party?,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            require(type == TransactionType.SALE || type == TransactionType.PURCHASE) {
                "Unsupported movement type."
            }
            require(product.id.isNotBlank()) { "Please select a product." }
            require(quantity > 0.0) { "Quantity must be greater than zero." }
            require(unitPrice >= 0.0) { "Unit price cannot be negative." }
            require(discount >= 0.0) { "Discount cannot be negative." }
            if (type == TransactionType.SALE) {
                require(product.quantity >= quantity) {
                    "Insufficient stock (${product.quantity} ${product.unit} available)."
                }
            }

            val gross = quantity * unitPrice
            val totalAmount = (gross - discount).coerceAtLeast(0.0)
            val safePaid = paidAmount.coerceIn(0.0, totalAmount)
            val unpaid = (totalAmount - safePaid).coerceAtLeast(0.0)

            val delta = if (type == TransactionType.SALE) -quantity else quantity
            val prodRef = userDoc(uid).collection("products").document(product.id)
            val txRef = userDoc(uid).collection("transactions").document()
            docPath = txRef.path

            val txPayload = mapOf(
                "userId" to uid,
                "type" to type.name,
                "productId" to product.id,
                "productName" to product.name.take(100),
                "storeId" to product.storeId,
                "storeName" to product.storeName.take(80),
                "partyId" to party?.id?.ifBlank { null },
                "partyName" to party?.name?.take(100)?.ifBlank { null },
                "quantity" to quantity,
                "unitPrice" to unitPrice,
                "discount" to discount,
                "totalAmount" to totalAmount,
                "paidAmount" to safePaid,
                "costPriceAtSale" to product.costPrice,
                "notes" to notes.trim().take(300).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            val prodUpdates = mutableMapOf<String, Any>(
                "quantity" to FieldValue.increment(delta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (type == TransactionType.PURCHASE && unitPrice >= 0.0) {
                prodUpdates["costPrice"] = unitPrice
            }
            batch.update(prodRef, prodUpdates)
            batch.set(txRef, txPayload)

            if (party != null && party.id.isNotBlank() && unpaid > 0.0) {
                val partyRef = userDoc(uid).collection("parties").document(party.id)
                batch.update(
                    partyRef,
                    mapOf(
                        "balanceDue" to FieldValue.increment(unpaid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun transferStock(
        sourceProduct: Product,
        targetStore: Store,
        existingTargetProduct: Product?,
        quantity: Double,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            require(sourceProduct.id.isNotBlank()) { "Invalid source product." }
            require(targetStore.id.isNotBlank() && targetStore.id != sourceProduct.storeId) {
                "Select a different destination store."
            }
            require(quantity > 0.0) { "Transfer quantity must be greater than zero." }
            require(sourceProduct.quantity >= quantity) {
                "Insufficient stock to transfer (${sourceProduct.quantity} ${sourceProduct.unit} available)."
            }

            val sourceRef = userDoc(uid).collection("products").document(sourceProduct.id)
            val txRef = userDoc(uid).collection("transactions").document()
            docPath = txRef.path

            val batch = db.batch()
            batch.update(
                sourceRef,
                mapOf(
                    "quantity" to FieldValue.increment(-quantity),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (existingTargetProduct != null && existingTargetProduct.id.isNotBlank()) {
                val targetRef = userDoc(uid).collection("products").document(existingTargetProduct.id)
                batch.update(
                    targetRef,
                    mapOf(
                        "quantity" to FieldValue.increment(quantity),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val newTargetRef = userDoc(uid).collection("products").document()
                val newProdPayload = mapOf(
                    "userId" to uid,
                    "name" to sourceProduct.name.take(100),
                    "sku" to sourceProduct.sku.take(60).ifBlank { null },
                    "category" to sourceProduct.category.take(50),
                    "storeId" to targetStore.id,
                    "storeName" to targetStore.name.take(80),
                    "unit" to sourceProduct.unit.take(20),
                    "quantity" to quantity,
                    "minStockAlert" to sourceProduct.minStockAlert,
                    "costPrice" to sourceProduct.costPrice,
                    "sellPrice" to sourceProduct.sellPrice,
                    "notes" to sourceProduct.notes.take(300).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(newTargetRef, newProdPayload)
            }

            val txPayload = mapOf(
                "userId" to uid,
                "type" to TransactionType.TRANSFER.name,
                "productId" to sourceProduct.id,
                "productName" to sourceProduct.name.take(100),
                "storeId" to sourceProduct.storeId,
                "storeName" to sourceProduct.storeName.take(80),
                "targetStoreId" to targetStore.id,
                "targetStoreName" to targetStore.name.take(80),
                "quantity" to quantity,
                "unitPrice" to sourceProduct.costPrice,
                "discount" to 0.0,
                "totalAmount" to quantity * sourceProduct.costPrice,
                "paidAmount" to quantity * sourceProduct.costPrice,
                "costPriceAtSale" to sourceProduct.costPrice,
                "notes" to notes.trim().take(300).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(txRef, txPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Customers & Suppliers (Parties) ---

    suspend fun saveParty(
        partyId: String?,
        name: String,
        partyType: PartyType,
        phone: String,
        email: String,
        address: String,
        balanceDue: Double,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/parties"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            val cleanEmail = email.trim()
            val cleanAddress = address.trim()
            val cleanNotes = notes.trim()
            require(cleanName.length in 1..100) { "Name must be 1–100 characters." }
            require(cleanPhone.length <= 30) { "Phone must be 30 characters or fewer." }
            require(cleanEmail.length <= 100) { "Email must be 100 characters or fewer." }
            require(cleanAddress.length <= 200) { "Address must be 200 characters or fewer." }
            require(balanceDue >= 0.0) { "Balance due cannot be negative." }
            require(cleanNotes.length <= 300) { "Notes must be 300 characters or fewer." }

            val col = userDoc(uid).collection("parties")
            val ref = if (partyId.isNullOrBlank()) col.document() else col.document(partyId)
            docPath = ref.path

            if (partyId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "partyType" to partyType.name,
                    "phone" to cleanPhone.ifBlank { null },
                    "email" to cleanEmail.ifBlank { null },
                    "address" to cleanAddress.ifBlank { null },
                    "balanceDue" to balanceDue,
                    "notes" to cleanNotes.ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to cleanName,
                    "partyType" to partyType.name,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "address" to cleanAddress,
                    "balanceDue" to balanceDue,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (partyId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun settlePartyBalance(party: Party, paymentAmount: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/parties/${party.id}"
        return try {
            val uid = requireUserId()
            require(party.id.isNotBlank()) { "Invalid party ID." }
            require(paymentAmount > 0.0) { "Payment amount must be greater than zero." }
            val newBalance = (party.balanceDue - paymentAmount).coerceAtLeast(0.0)
            val ref = userDoc(uid).collection("parties").document(party.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "balanceDue" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteParty(partyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/parties/$partyId"
        return try {
            val uid = requireUserId()
            require(partyId.isNotBlank()) { "Party ID cannot be blank." }
            val ref = userDoc(uid).collection("parties").document(partyId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Operating Expenses ---

    suspend fun saveExpense(
        expenseId: String?,
        title: String,
        category: String,
        amount: Double,
        store: Store?,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanCategory = category.trim().ifBlank { "Other" }
            val cleanNotes = notes.trim()
            require(cleanTitle.length in 1..100) { "Expense title must be 1–100 characters." }
            require(cleanCategory.length in 1..50) { "Category must be 1–50 characters." }
            require(amount > 0.0) { "Expense amount must be greater than zero." }
            require(cleanNotes.length <= 300) { "Notes must be 300 characters or fewer." }

            val col = userDoc(uid).collection("expenses")
            val ref = if (expenseId.isNullOrBlank()) col.document() else col.document(expenseId)
            docPath = ref.path

            if (expenseId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "amount" to amount,
                    "storeId" to store?.id?.ifBlank { null },
                    "storeName" to store?.name?.take(80)?.ifBlank { null },
                    "notes" to cleanNotes.ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "amount" to amount,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (store != null && store.id.isNotBlank()) {
                    updates["storeId"] = store.id
                    updates["storeName"] = store.name.take(80)
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (expenseId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank()) { "Expense ID cannot be blank." }
            val ref = userDoc(uid).collection("expenses").document(expenseId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
