package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.ProjectStatus
import com.example.model.RemixProject
import com.example.model.StyleBlueprint
import com.example.model.TimelineSlot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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

interface CutSyncDataRepository {
    fun observeBlueprints(userId: String): Flow<List<StyleBlueprint>>
    fun observeProjects(userId: String): Flow<List<RemixProject>>
    suspend fun saveBlueprint(blueprint: StyleBlueprint): Result<String>
    suspend fun deleteBlueprint(userId: String, blueprintId: String): Result<Unit>
    suspend fun createProject(project: RemixProject): Result<String>
    suspend fun updateProjectTimeline(
        userId: String,
        projectId: String,
        title: String,
        slots: List<TimelineSlot>,
        colorMood: ColorMood,
        captionPlacement: CaptionPlacement,
        status: ProjectStatus = ProjectStatus.READY,
    ): Result<Unit>
    suspend fun markProjectExported(
        userId: String,
        projectId: String,
        exportedUri: String,
    ): Result<Unit>
    suspend fun deleteProject(userId: String, projectId: String): Result<Unit>
}

class CutSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : CutSyncDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud projects.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in account changed; refusing cross-user access.")
        }
        return uid
    }

    override fun observeBlueprints(userId: String): Flow<List<StyleBlueprint>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/blueprints"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("blueprints")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StyleBlueprint::class.java,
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

    override fun observeProjects(userId: String): Flow<List<RemixProject>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemixProject::class.java,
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

    override suspend fun saveBlueprint(blueprint: StyleBlueprint): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/blueprints"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("blueprints")
            val docRef = if (blueprint.id.isNotBlank()) colRef.document(blueprint.id) else colRef.document()
            docPath = docRef.path
            docRef.set(blueprint.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteBlueprint(userId: String, blueprintId: String): Result<Unit> {
        val docPath = "users/$userId/blueprints/$blueprintId"
        return try {
            val uid = requireUserId(userId)
            require(blueprintId.isNotBlank()) { "Blueprint ID cannot be blank" }
            db.collection("users").document(uid)
                .collection("blueprints").document(blueprintId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun createProject(project: RemixProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("projects")
            val docRef = if (project.id.isNotBlank()) colRef.document(project.id) else colRef.document()
            docPath = docRef.path
            docRef.set(project.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProjectTimeline(
        userId: String,
        projectId: String,
        title: String,
        slots: List<TimelineSlot>,
        colorMood: ColorMood,
        captionPlacement: CaptionPlacement,
        status: ProjectStatus,
    ): Result<Unit> {
        val docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            require(slots.isNotEmpty()) { "Timeline must contain at least one slot" }
            val safeSlots = slots.take(30).mapIndexed { idx, slot ->
                slot.copy(slotIndex = idx).toMap()
            }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(
                    mapOf(
                        "title" to title.trim().take(120).ifBlank { "Untitled Remix" },
                        "slots" to safeSlots,
                        "colorMood" to colorMood.name,
                        "captionPlacement" to captionPlacement.name,
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markProjectExported(
        userId: String,
        projectId: String,
        exportedUri: String,
    ): Result<Unit> {
        val docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(
                    mapOf(
                        "status" to ProjectStatus.EXPORTED.name,
                        "lastExportedUri" to exportedUri.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId(userId)
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
