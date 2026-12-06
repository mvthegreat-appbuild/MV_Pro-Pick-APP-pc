package com.example.data

import android.content.Context
import com.example.R
import com.example.model.PaperProfile
import com.example.model.PaperTrade
import com.example.model.PaperTradeStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PaperTradeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeTrades(userId: String): Flow<List<PaperTrade>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/paper_trades"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("paper_trades")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaperTrade::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<PaperProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/paper_profile/settings"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("paper_profile")
                .document("settings")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PaperProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStartingCapital(capital: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/paper_profile/settings"
        return try {
            val uid = requireUserId()
            require(capital.isFinite() && capital in 1000.0..1_000_000_000.0) {
                "Capital must be between ₹1,000 and ₹100 Cr."
            }
            val docRef = db.collection("users")
                .document(uid)
                .collection("paper_profile")
                .document("settings")
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "startingCapital" to capital,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "startingCapital" to capital,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createSwingTrade(
        symbol: String,
        companyName: String,
        entryPrice: Double,
        targetPrice: Double,
        stopLossPrice: Double,
        quantity: Long,
        plannedDays: Long,
        notes: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/paper_trades"
        return try {
            val uid = requireUserId()
            require(symbol.isNotBlank() && symbol.length <= 32) { "Invalid stock symbol." }
            require(entryPrice > 0.0 && targetPrice > entryPrice && stopLossPrice > 0.0 && stopLossPrice < entryPrice) {
                "Invalid swing price levels."
            }
            require(quantity in 1L..10_000_000L) { "Invalid quantity." }
            require(plannedDays in 2L..365L) { "Swing trade requires 2 to 365 days." }

            val docRef = db.collection("users")
                .document(uid)
                .collection("paper_trades")
                .document()
            docPath = docRef.path

            @Suppress("UNCHECKED_CAST")
            val payload = mapOf(
                "userId" to uid,
                "symbol" to symbol,
                "companyName" to companyName,
                "tradeMode" to "SWING",
                "entryPrice" to entryPrice,
                "targetPrice" to targetPrice,
                "stopLossPrice" to stopLossPrice,
                "quantity" to quantity,
                "plannedDays" to plannedDays,
                "status" to PaperTradeStatus.OPEN.key,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOpenSwingTrade(
        tradeId: String,
        companyName: String,
        entryPrice: Double,
        targetPrice: Double,
        stopLossPrice: Double,
        quantity: Long,
        plannedDays: Long,
        notes: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/paper_trades/$tradeId"
        return try {
            val uid = requireUserId()
            require(tradeId.isNotBlank()) { "Trade ID must not be blank." }
            require(entryPrice > 0.0 && targetPrice > entryPrice && stopLossPrice > 0.0 && stopLossPrice < entryPrice) {
                "Invalid swing price levels."
            }
            require(quantity in 1L..10_000_000L) { "Invalid quantity." }
            require(plannedDays in 2L..365L) { "Swing trade requires 2 to 365 days." }

            val docRef = db.collection("users")
                .document(uid)
                .collection("paper_trades")
                .document(tradeId)
            docPath = docRef.path

            @Suppress("UNCHECKED_CAST")
            val payload = mapOf(
                "companyName" to companyName.trim().take(100).ifEmpty { "Equity" },
                "entryPrice" to entryPrice,
                "targetPrice" to targetPrice,
                "stopLossPrice" to stopLossPrice,
                "quantity" to quantity,
                "plannedDays" to plannedDays,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeSwingTrade(
        tradeId: String,
        status: PaperTradeStatus,
        exitPrice: Double,
        actualDaysTaken: Long,
        notes: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/paper_trades/$tradeId"
        return try {
            val uid = requireUserId()
            require(tradeId.isNotBlank()) { "Trade ID must not be blank." }
            require(status != PaperTradeStatus.OPEN) { "Close status must be terminal." }
            require(exitPrice.isFinite() && exitPrice > 0.0 && exitPrice <= 10_000_000.0) {
                "Invalid exit price."
            }
            require(actualDaysTaken in 1L..3650L) { "Time taken must be 1 to 3650 days." }

            val docRef = db.collection("users")
                .document(uid)
                .collection("paper_trades")
                .document(tradeId)
            docPath = docRef.path

            @Suppress("UNCHECKED_CAST")
            val payload = mapOf(
                "status" to status.key,
                "exitPrice" to exitPrice,
                "actualDaysTaken" to actualDaysTaken,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTrade(tradeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/paper_trades/$tradeId"
        return try {
            val uid = requireUserId()
            require(tradeId.isNotBlank()) { "Trade ID must not be blank." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("paper_trades")
                .document(tradeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
