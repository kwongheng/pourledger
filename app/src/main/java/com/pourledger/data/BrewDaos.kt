package com.pourledger.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class BrewRow(@Embedded val brew: Brew, val beanName: String, val roaster: String, val roastDate: String)

/** A bag as shown in the brew form. gone is true if the bag or its bean was deleted. */
data class BagChoice(val bagId: String, val beanName: String, val roaster: String, val roastDate: String, val gone: Boolean)

@Dao
interface BrewDao {
    @Query(
        """SELECT brew.*, bean.name AS beanName, bean.roaster AS roaster, bag.roastDate AS roastDate
           FROM brew JOIN bag ON bag.id = brew.bagId JOIN bean ON bean.id = bag.beanId
           WHERE brew.deleted = 0 ORDER BY brew.brewedAt DESC"""
    )
    fun list(): Flow<List<BrewRow>>

    @Query(
        """SELECT bag.id AS bagId, bean.name AS beanName, bean.roaster AS roaster, bag.roastDate AS roastDate,
           (bag.deleted OR bean.deleted) AS gone
           FROM bag JOIN bean ON bean.id = bag.beanId ORDER BY bean.name, bag.roastDate DESC"""
    )
    fun bagChoices(): Flow<List<BagChoice>>

    @Query("SELECT * FROM brew WHERE id = :id")
    suspend fun get(id: String): Brew?

    @Query("SELECT * FROM brew_pour WHERE brewId = :brewId AND deleted = 0 ORDER BY position")
    suspend fun pours(brewId: String): List<BrewPour>

    @Query("SELECT * FROM brew WHERE deleted = 0 ORDER BY brewedAt DESC LIMIT 1")
    suspend fun latest(): Brew?

    @Upsert suspend fun upsert(brew: Brew)
    @Upsert suspend fun upsertPours(pours: List<BrewPour>)

    @Query("UPDATE brew_pour SET deleted = 1, updatedAt = :at WHERE brewId = :brewId AND deleted = 0")
    suspend fun markPours(brewId: String, at: Long)

    @Query("UPDATE brew SET deleted = 1, updatedAt = :at WHERE id = :id")
    suspend fun markBrew(id: String, at: Long)

    @Transaction
    suspend fun save(brew: Brew, steps: List<PourStep>) {
        upsert(brew)
        markPours(brew.id, now())
        upsertPours(steps.map { BrewPour(brewId = brew.id, step = it) })
    }

    @Transaction
    suspend fun delete(id: String) {
        val at = now()
        markPours(id, at)
        markBrew(id, at)
    }
}

/** Equipment and pour structures. Lists include deleted rows so that old brews keep their names. */
@Dao
interface SetupDao {
    @Query("SELECT * FROM grinder ORDER BY name") fun grinders(): Flow<List<Grinder>>
    @Query("SELECT * FROM dripper ORDER BY name") fun drippers(): Flow<List<Dripper>>
    @Query("SELECT * FROM paper ORDER BY name") fun papers(): Flow<List<Paper>>
    @Query("SELECT * FROM pour_structure ORDER BY name") fun structures(): Flow<List<PourStructure>>

    @Upsert suspend fun save(item: Grinder)
    @Upsert suspend fun save(item: Dripper)
    @Upsert suspend fun save(item: Paper)
    @Upsert suspend fun save(item: PourStructure)
    @Upsert suspend fun savePours(pours: List<Pour>)

    @Query("SELECT * FROM pour_structure WHERE id = :id")
    suspend fun structure(id: String): PourStructure?

    @Query("SELECT * FROM pour WHERE structureId = :id AND deleted = 0 ORDER BY position")
    suspend fun pours(id: String): List<Pour>

    @Query("UPDATE pour SET deleted = 1, updatedAt = :at WHERE structureId = :id AND deleted = 0")
    suspend fun markPours(id: String, at: Long)

    @Transaction
    suspend fun saveStructure(structure: PourStructure, steps: List<PourStep>) {
        save(structure)
        markPours(structure.id, now())
        savePours(steps.map { Pour(structureId = structure.id, step = it) })
    }
}
