package com.pourledger.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BeanDao {
    @Query(
        """SELECT * FROM bean WHERE deleted = 0 AND
           (name LIKE '%' || :q || '%' OR roaster LIKE '%' || :q || '%' OR country LIKE '%' || :q || '%')
           ORDER BY createdAt DESC"""
    )
    fun search(q: String): Flow<List<Bean>>

    @Query("SELECT * FROM bean WHERE id = :id")
    suspend fun get(id: String): Bean?

    @Query("SELECT * FROM bag WHERE beanId = :beanId AND deleted = 0 ORDER BY roastDate DESC")
    fun bags(beanId: String): Flow<List<Bag>>

    @Query("SELECT * FROM photo WHERE beanId = :beanId AND deleted = 0")
    fun photos(beanId: String): Flow<List<Photo>>

    @Query("SELECT DISTINCT roaster FROM bean WHERE deleted = 0")
    suspend fun roasters(): List<String>

    @Upsert suspend fun save(bean: Bean)
    @Upsert suspend fun save(bag: Bag)
    @Upsert suspend fun save(photo: Photo)

    // Deleting only marks rows, so the deletion can reach other devices.
    @Query("UPDATE photo SET deleted = 1, updatedAt = :at WHERE id = :id")
    suspend fun deletePhoto(id: String, at: Long = now())

    @Query("UPDATE bag SET deleted = 1, updatedAt = :at WHERE id = :id")
    suspend fun markBag(id: String, at: Long)

    @Query("UPDATE photo SET deleted = 1, updatedAt = :at WHERE bagId = :bagId")
    suspend fun markBagPhotos(bagId: String, at: Long)

    @Query("UPDATE bean SET deleted = 1, updatedAt = :at WHERE id = :id")
    suspend fun markBean(id: String, at: Long)

    @Query("UPDATE bag SET deleted = 1, updatedAt = :at WHERE beanId = :id")
    suspend fun markBeanBags(id: String, at: Long)

    @Query("UPDATE photo SET deleted = 1, updatedAt = :at WHERE beanId = :id")
    suspend fun markBeanPhotos(id: String, at: Long)

    @Transaction
    suspend fun deleteBag(id: String) {
        val at = now()
        markBagPhotos(id, at)
        markBag(id, at)
    }

    @Transaction
    suspend fun deleteBean(id: String) {
        val at = now()
        markBeanPhotos(id, at)
        markBeanBags(id, at)
        markBean(id, at)
    }
}

@Database(
    entities = [Bean::class, Bag::class, Photo::class, Grinder::class, Dripper::class, Paper::class,
        PourStructure::class, Pour::class, Brew::class, BrewPour::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDb : RoomDatabase() {
    abstract fun beans(): BeanDao
    abstract fun brews(): BrewDao
    abstract fun setup(): SetupDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "pourledger.db")
                .build().also { instance = it }
        }
    }
}
