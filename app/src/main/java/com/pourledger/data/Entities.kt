package com.pourledger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

// Every table has a UUID id, updatedAt and deleted, so that two devices can be merged later.
fun newId() = UUID.randomUUID().toString()
fun now() = System.currentTimeMillis()

@Entity(tableName = "bean")
data class Bean(
    @PrimaryKey val id: String = newId(),
    val createdAt: Long = now(),
    val roaster: String = "",
    val name: String = "",
    val country: String = "",
    val region: String = "",
    val farm: String = "",
    val varietal: String = "",
    val process: String = "",
    val roasterNotes: String = "",
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

@Entity(
    tableName = "bag",
    foreignKeys = [ForeignKey(entity = Bean::class, parentColumns = ["id"], childColumns = ["beanId"])],
    indices = [Index("beanId")],
)
data class Bag(
    @PrimaryKey val id: String = newId(),
    val beanId: String,
    val roastDate: String, // yyyy-MM-dd
    val addedAt: Long = now(),
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

/** A photo belongs to a bean (bagId is null) or to one of its bags. */
@Entity(
    tableName = "photo",
    foreignKeys = [
        ForeignKey(entity = Bean::class, parentColumns = ["id"], childColumns = ["beanId"]),
        ForeignKey(entity = Bag::class, parentColumns = ["id"], childColumns = ["bagId"]),
    ],
    indices = [Index("beanId"), Index("bagId")],
)
data class Photo(
    @PrimaryKey val id: String = newId(),
    val beanId: String,
    val bagId: String? = null,
    val fileName: String,
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
)

@Entity(tableName = "grinder")
data class Grinder(
    @PrimaryKey val id: String = newId(), val name: String,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)

@Entity(tableName = "dripper")
data class Dripper(
    @PrimaryKey val id: String = newId(), val name: String, val hasSwitch: Boolean = false,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)

@Entity(tableName = "paper")
data class Paper(
    @PrimaryKey val id: String = newId(), val name: String,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)

@Entity(tableName = "pour_structure")
data class PourStructure(
    @PrimaryKey val id: String = newId(), val name: String, val hybrid: Boolean = false,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)

/** One pour. position 0 is the bloom. */
data class PourStep(
    val position: Int,
    val grams: Double,
    val height: String? = null,  // LOW, HIGH
    val speed: String? = null,   // SLOW, FAST
    val pattern: String? = null, // CENTER, CIRCULAR
    val switchOpen: Boolean? = null, // null when the dripper has no switch
    val endSeconds: Int,         // counted from the start of the brew
    val tempC: Double? = null,
)

@Entity(
    tableName = "pour",
    foreignKeys = [ForeignKey(entity = PourStructure::class, parentColumns = ["id"], childColumns = ["structureId"])],
    indices = [Index("structureId")],
)
data class Pour(
    @PrimaryKey val id: String = newId(), val structureId: String,
    @androidx.room.Embedded val step: PourStep,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)

@Entity(
    tableName = "brew",
    foreignKeys = [
        ForeignKey(entity = Bag::class, parentColumns = ["id"], childColumns = ["bagId"]),
        ForeignKey(entity = Grinder::class, parentColumns = ["id"], childColumns = ["grinderId"]),
        ForeignKey(entity = Dripper::class, parentColumns = ["id"], childColumns = ["dripperId"]),
        ForeignKey(entity = Paper::class, parentColumns = ["id"], childColumns = ["paperId"]),
        ForeignKey(entity = PourStructure::class, parentColumns = ["id"], childColumns = ["structureId"]),
    ],
    indices = [Index("bagId"), Index("grinderId"), Index("dripperId"), Index("paperId"), Index("structureId")],
)
data class Brew(
    @PrimaryKey val id: String = newId(),
    val brewedAt: Long = now(),
    val bagId: String,
    val grinderId: String? = null,
    val grindSetting: String = "",
    val dripperId: String? = null,
    val paperId: String? = null,
    val structureId: String? = null,
    val waterTempC: Double? = null,
    val doseG: Double,
    val waterInG: Double? = null,
    val beverageOutG: Double? = null,
    val totalSeconds: Int? = null,
    val tdsPercent: Double? = null,
    val acidity: Int? = null,   // 0 None .. 3 High
    val sweetness: Int? = null, // 0 None .. 3 High
    val bitterness: String = "",
    val aroma: String = "",
    val notes: String = "",
    val rating: Int? = null,    // 1..10
    val updatedAt: Long = now(),
    val deleted: Boolean = false,
) {
    /** Extraction yield %, calculated and never stored. */
    val extractionYield: Double?
        get() = if (tdsPercent != null && beverageOutG != null && doseG > 0) tdsPercent * beverageOutG / doseG else null
}

/** The pours actually used in a brew, copied so later edits to a structure leave history alone. */
@Entity(
    tableName = "brew_pour",
    foreignKeys = [ForeignKey(entity = Brew::class, parentColumns = ["id"], childColumns = ["brewId"])],
    indices = [Index("brewId")],
)
data class BrewPour(
    @PrimaryKey val id: String = newId(), val brewId: String,
    @androidx.room.Embedded val step: PourStep,
    val updatedAt: Long = now(), val deleted: Boolean = false,
)
