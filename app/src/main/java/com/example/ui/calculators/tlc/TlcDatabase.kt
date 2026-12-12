package com.example.ui.calculators.tlc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import com.example.data.db.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Room [TypeConverter]s for TLC enums.
 */
class TlcTypeConverters {
    @TypeConverter
    fun fromStationaryPhase(phase: TlcStationaryPhase?): String {
        return (phase ?: TlcStationaryPhase.NORMAL_PHASE_SILICA).name
    }

    @TypeConverter
    fun toStationaryPhase(value: String?): TlcStationaryPhase {
        return TlcStationaryPhase.fromNameOrDefault(value)
    }

    @TypeConverter
    fun fromSpotRole(role: TlcSpotRole?): String {
        return (role ?: TlcSpotRole.UNKNOWN).name
    }

    @TypeConverter
    fun toSpotRole(value: String?): TlcSpotRole {
        return TlcSpotRole.fromNameOrDefault(value)
    }

    @TypeConverter
    fun fromLane(lane: TlcLane?): String {
        return (lane ?: TlcLane.REACTION_MIX).name
    }

    @TypeConverter
    fun toLane(value: String?): TlcLane {
        return TlcLane.fromNameOrDefault(value)
    }
}

/**
 * Room DAO supporting full CRUD for [TlcReactionProfile], unlimited [TlcPlateEntry] records
 * per profile, and [TlcSpot] annotations per plate.
 */
@Dao
interface TlcDao {

    // -------------------------------------------------------------------------
    // Reaction Profiles
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM tlc_reaction_profiles ORDER BY updatedAt DESC")
    fun observeAllProfiles(): Flow<List<TlcReactionProfile>>

    @Query("SELECT * FROM tlc_reaction_profiles ORDER BY updatedAt DESC")
    suspend fun getAllProfilesOnce(): List<TlcReactionProfile>

    @Query("SELECT * FROM tlc_reaction_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: String): TlcReactionProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: TlcReactionProfile)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<TlcReactionProfile>)

    @Query("DELETE FROM tlc_reaction_profiles WHERE id = :profileId")
    suspend fun deleteProfileById(profileId: String)

    // -------------------------------------------------------------------------
    // TLC Plates
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM tlc_plate_entries WHERE profileId = :profileId ORDER BY timestamp ASC")
    fun observePlatesForProfile(profileId: String): Flow<List<TlcPlateEntry>>

    @Query("SELECT * FROM tlc_plate_entries ORDER BY timestamp ASC")
    fun observeAllPlates(): Flow<List<TlcPlateEntry>>

    @Query("SELECT * FROM tlc_plate_entries WHERE profileId = :profileId ORDER BY timestamp ASC")
    suspend fun getPlatesForProfileOnce(profileId: String): List<TlcPlateEntry>

    @Query("SELECT * FROM tlc_plate_entries ORDER BY timestamp ASC")
    suspend fun getAllPlatesOnce(): List<TlcPlateEntry>

    @Query("SELECT * FROM tlc_plate_entries WHERE id = :plateId LIMIT 1")
    suspend fun getPlateById(plateId: String): TlcPlateEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlate(plate: TlcPlateEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlates(plates: List<TlcPlateEntry>)

    @Query("DELETE FROM tlc_plate_entries WHERE id = :plateId")
    suspend fun deletePlateById(plateId: String)

    @Query("DELETE FROM tlc_plate_entries WHERE profileId = :profileId")
    suspend fun deletePlatesByProfileId(profileId: String)

    // -------------------------------------------------------------------------
    // TLC Spots
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM tlc_spots WHERE plateId = :plateId ORDER BY x ASC, y DESC")
    fun observeSpotsForPlate(plateId: String): Flow<List<TlcSpot>>

    @Query("SELECT * FROM tlc_spots ORDER BY x ASC, y DESC")
    fun observeAllSpots(): Flow<List<TlcSpot>>

    @Query("SELECT * FROM tlc_spots WHERE plateId = :plateId ORDER BY x ASC, y DESC")
    suspend fun getSpotsForPlateOnce(plateId: String): List<TlcSpot>

    @Query("SELECT * FROM tlc_spots ORDER BY x ASC, y DESC")
    suspend fun getAllSpotsOnce(): List<TlcSpot>

    @Query("SELECT * FROM tlc_spots WHERE id = :spotId LIMIT 1")
    suspend fun getSpotById(spotId: String): TlcSpot?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpot(spot: TlcSpot)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpots(spots: List<TlcSpot>)

    @Query("DELETE FROM tlc_spots WHERE id = :spotId")
    suspend fun deleteSpotById(spotId: String)

    @Query("DELETE FROM tlc_spots WHERE plateId = :plateId")
    suspend fun deleteSpotsByPlateId(plateId: String)

    @Query("DELETE FROM tlc_spots WHERE plateId IN (:plateIds)")
    suspend fun deleteSpotsByPlateIds(plateIds: List<String>)
}

/**
 * Local Repository coordinating TLC Reaction Profiles, Chronological TLC Plates, Spot annotations,
 * permanent image file storage via [TlcImageStorage], and SharedPreferences JSON synchronization
 * (matching the persistence architecture of `PhAnalyzerViewModel` / `ph_strip_profiles_prefs`).
 */
class TlcRepository(
    context: Context,
    private val tlcDao: TlcDao = DatabaseProvider.getDatabase(context.applicationContext).tlcDao()
) {
    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val allProfiles: Flow<List<TlcReactionProfile>> = tlcDao.observeAllProfiles()
    val allPlates: Flow<List<TlcPlateEntry>> = tlcDao.observeAllPlates()
    val allSpots: Flow<List<TlcSpot>> = tlcDao.observeAllSpots()

    fun observePlatesForProfile(profileId: String): Flow<List<TlcPlateEntry>> {
        return tlcDao.observePlatesForProfile(profileId)
    }

    fun observeSpotsForPlate(plateId: String): Flow<List<TlcSpot>> {
        return tlcDao.observeSpotsForPlate(plateId)
    }

    fun observePlatesWithSpotsForProfile(profileId: String): Flow<List<TlcPlateWithSpots>> {
        return combine(
            tlcDao.observePlatesForProfile(profileId),
            tlcDao.observeAllSpots()
        ) { plates, spots ->
            val spotsByPlate = spots.groupBy { it.plateId }
            plates.sortedBy { it.timestamp }.map { plate ->
                TlcPlateWithSpots(
                    plate = plate,
                    spots = spotsByPlate[plate.id].orEmpty()
                )
            }
        }
    }

    fun observeProfileWithPlates(profileId: String): Flow<TlcProfileWithPlates?> {
        return combine(
            tlcDao.observeAllProfiles(),
            observePlatesWithSpotsForProfile(profileId)
        ) { profiles, platesWithSpots ->
            val profile = profiles.firstOrNull { it.id == profileId } ?: return@combine null
            TlcProfileWithPlates(
                profile = profile,
                plates = platesWithSpots
            )
        }
    }

    /**
     * Ensures that if the database is empty on first launch, any profiles stored in JSON preferences
     * are restored into Room.
     */
    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        val currentProfiles = tlcDao.getAllProfilesOnce()
        if (currentProfiles.isEmpty()) {
            val restoredFromPrefs = restoreFromJsonPrefsIfAvailable()
            if (!restoredFromPrefs) {
                syncToJsonPrefs()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Profile CRUD
    // -------------------------------------------------------------------------

    suspend fun createOrUpdateProfile(profile: TlcReactionProfile): TlcReactionProfile =
        withContext(Dispatchers.IO) {
            val cleanProfile = profile.copy(
                reactionName = profile.reactionName.trim().ifEmpty { "Untitled Reaction" },
                solventSystem = profile.solventSystem.trim().ifEmpty { "Hexanes : EtOAc (7:3)" },
                updatedAt = System.currentTimeMillis()
            )
            tlcDao.upsertProfile(cleanProfile)
            syncToJsonPrefs()
            cleanProfile
        }

    suspend fun getProfileById(profileId: String): TlcReactionProfile? =
        withContext(Dispatchers.IO) {
            tlcDao.getProfileById(profileId)
        }

    suspend fun getAllProfilesOnce(): List<TlcReactionProfile> =
        withContext(Dispatchers.IO) {
            tlcDao.getAllProfilesOnce()
        }

    /**
     * Deletes a [TlcReactionProfile], all of its [TlcPlateEntry] records, all of their [TlcSpot]s,
     * and permanently removes every associated plate image from `context.filesDir/tlc_images/`.
     */
    suspend fun deleteProfile(profileId: String) = withContext(Dispatchers.IO) {
        val plates = tlcDao.getPlatesForProfileOnce(profileId)
        if (plates.isNotEmpty()) {
            TlcImageStorage.deleteImagesForPlates(plates)
            val plateIds = plates.map { it.id }
            tlcDao.deleteSpotsByPlateIds(plateIds)
            tlcDao.deletePlatesByProfileId(profileId)
        }
        tlcDao.deleteProfileById(profileId)
        syncToJsonPrefs()
    }

    // -------------------------------------------------------------------------
    // Plate CRUD & Image Persistence
    // -------------------------------------------------------------------------

    suspend fun createOrUpdatePlate(
        plate: TlcPlateEntry,
        recalculateSpotsRf: Boolean = true
    ): TlcPlateEntry = withContext(Dispatchers.IO) {
        val spots = tlcDao.getSpotsForPlateOnce(plate.id)
        val updatedSpots = if (recalculateSpotsRf && spots.isNotEmpty()) {
            spots.map { spot ->
                val newRf = TlcAnalyzerEngine.calculateRf(
                    spotY = spot.y,
                    baselineY = plate.baselineY,
                    solventFrontY = plate.solventFrontY
                )
                spot.copy(rfValue = newRf)
            }.also { recalculated ->
                tlcDao.upsertSpots(recalculated)
            }
        } else {
            spots
        }

        val finalPlate = if (updatedSpots.isNotEmpty()) {
            val earliestSpots = getEarliestPlateSpotsForProfile(plate.profileId, plate.id)
            val progress = TlcAnalyzerEngine.analyzePlateProgress(
                spots = updatedSpots,
                earliestPlateSpots = earliestSpots
            )
            plate.copy(
                estimatedProgressPercent = progress.estimatedProgressPercent,
                progressStatus = progress.progressStatus
            )
        } else {
            plate
        }

        tlcDao.upsertPlate(finalPlate)
        touchProfileTimestamp(finalPlate.profileId)
        syncToJsonPrefs()
        finalPlate
    }

    suspend fun getPlateById(plateId: String): TlcPlateEntry? = withContext(Dispatchers.IO) {
        tlcDao.getPlateById(plateId)
    }

    suspend fun getPlatesForProfileOnce(profileId: String): List<TlcPlateEntry> =
        withContext(Dispatchers.IO) {
            tlcDao.getPlatesForProfileOnce(profileId)
        }

    /**
     * Copies & compresses a picked/captured image [Uri] into `context.filesDir/tlc_images/`
     * and attaches it to the specified plate (deleting the old image file if one existed).
     */
    suspend fun attachImageUriToPlate(plateId: String, sourceUri: Uri): TlcPlateEntry? =
        withContext(Dispatchers.IO) {
            val existingPlate = tlcDao.getPlateById(plateId) ?: return@withContext null
            val savedPath = TlcImageStorage.saveImageFromUri(
                context = appContext,
                sourceUri = sourceUri,
                plateId = plateId
            ) ?: return@withContext null

            if (existingPlate.imagePath.isNotBlank() && existingPlate.imagePath != savedPath) {
                TlcImageStorage.deleteImageFile(existingPlate.imagePath)
            }

            // Re-sample spot intensities if spots already exist on this plate
            val bitmap = TlcImageStorage.loadBitmap(savedPath)
            if (bitmap != null) {
                val spots = tlcDao.getSpotsForPlateOnce(plateId)
                if (spots.isNotEmpty()) {
                    val resampled = spots.map { spot ->
                        val intensity = TlcAnalyzerEngine.sampleSpotIntensity(
                            bitmap = bitmap,
                            spotX = spot.x,
                            spotY = spot.y,
                            radius = spot.radius
                        )
                        spot.copy(relativeIntensity = intensity)
                    }
                    tlcDao.upsertSpots(resampled)
                }
            }

            val updatedPlate = existingPlate.copy(imagePath = savedPath)
            createOrUpdatePlate(updatedPlate, recalculateSpotsRf = true)
        }

    /**
     * Saves an in-memory [Bitmap] into `context.filesDir/tlc_images/` and attaches it to [plateId].
     */
    suspend fun attachBitmapToPlate(plateId: String, bitmap: Bitmap): TlcPlateEntry? =
        withContext(Dispatchers.IO) {
            val existingPlate = tlcDao.getPlateById(plateId) ?: return@withContext null
            val savedPath = TlcImageStorage.saveBitmap(
                context = appContext,
                bitmap = bitmap,
                plateId = plateId
            )
            if (existingPlate.imagePath.isNotBlank() && existingPlate.imagePath != savedPath) {
                TlcImageStorage.deleteImageFile(existingPlate.imagePath)
            }

            val spots = tlcDao.getSpotsForPlateOnce(plateId)
            if (spots.isNotEmpty()) {
                val resampled = spots.map { spot ->
                    val intensity = TlcAnalyzerEngine.sampleSpotIntensity(
                        bitmap = bitmap,
                        spotX = spot.x,
                        spotY = spot.y,
                        radius = spot.radius
                    )
                    spot.copy(relativeIntensity = intensity)
                }
                tlcDao.upsertSpots(resampled)
            }

            val updatedPlate = existingPlate.copy(imagePath = savedPath)
            createOrUpdatePlate(updatedPlate, recalculateSpotsRf = true)
        }

    /**
     * Deletes a [TlcPlateEntry], all of its [TlcSpot]s, and deletes its local image file
     * from `context.filesDir/tlc_images/`.
     */
    suspend fun deletePlate(plateId: String) = withContext(Dispatchers.IO) {
        val existing = tlcDao.getPlateById(plateId)
        if (existing != null) {
            TlcImageStorage.deleteImageFile(existing.imagePath)
            tlcDao.deleteSpotsByPlateId(plateId)
            tlcDao.deletePlateById(plateId)
            touchProfileTimestamp(existing.profileId)
            syncToJsonPrefs()
        }
    }

    // -------------------------------------------------------------------------
    // Spot CRUD & Automatic Rf / Conversion Recalculation
    // -------------------------------------------------------------------------

    suspend fun createOrUpdateSpot(
        spot: TlcSpot,
        plateBitmap: Bitmap? = null
    ): TlcSpot = withContext(Dispatchers.IO) {
        val plate = tlcDao.getPlateById(spot.plateId)
        val baselineY = plate?.baselineY ?: 0.85f
        val solventFrontY = plate?.solventFrontY ?: 0.15f

        val clampedX = spot.x.coerceIn(0f, 1f)
        val clampedY = spot.y.coerceIn(0f, 1f)
        val clampedRadius = spot.radius.coerceIn(0.01f, 0.25f)

        val calculatedRf = TlcAnalyzerEngine.calculateRf(
            spotY = clampedY,
            baselineY = baselineY,
            solventFrontY = solventFrontY
        )

        val sampledIntensity = if (plateBitmap != null) {
            TlcAnalyzerEngine.sampleSpotIntensity(
                bitmap = plateBitmap,
                spotX = clampedX,
                spotY = clampedY,
                radius = clampedRadius
            )
        } else {
            val loadedBitmap = TlcImageStorage.loadBitmap(plate?.imagePath)
            if (loadedBitmap != null) {
                TlcAnalyzerEngine.sampleSpotIntensity(
                    bitmap = loadedBitmap,
                    spotX = clampedX,
                    spotY = clampedY,
                    radius = clampedRadius
                )
            } else {
                spot.relativeIntensity.coerceIn(0f, 1f)
            }
        }

        val updatedSpot = spot.copy(
            x = clampedX,
            y = clampedY,
            radius = clampedRadius,
            name = spot.name.trim().ifEmpty { spot.role.displayName },
            rfValue = calculatedRf,
            relativeIntensity = sampledIntensity
        )

        tlcDao.upsertSpot(updatedSpot)
        recalculatePlateProgressInternal(spot.plateId)
        syncToJsonPrefs()
        updatedSpot
    }

    suspend fun replaceSpotsForPlate(
        plateId: String,
        spots: List<TlcSpot>
    ) = withContext(Dispatchers.IO) {
        val plate = tlcDao.getPlateById(plateId)
        val baselineY = plate?.baselineY ?: 0.85f
        val solventFrontY = plate?.solventFrontY ?: 0.15f

        val normalizedSpots = spots.map { spot ->
            val rf = TlcAnalyzerEngine.calculateRf(
                spotY = spot.y,
                baselineY = baselineY,
                solventFrontY = solventFrontY
            )
            spot.copy(
                plateId = plateId,
                x = spot.x.coerceIn(0f, 1f),
                y = spot.y.coerceIn(0f, 1f),
                rfValue = rf,
                relativeIntensity = spot.relativeIntensity.coerceIn(0f, 1f)
            )
        }

        tlcDao.deleteSpotsByPlateId(plateId)
        if (normalizedSpots.isNotEmpty()) {
            tlcDao.upsertSpots(normalizedSpots)
        }
        recalculatePlateProgressInternal(plateId)
        syncToJsonPrefs()
    }

    suspend fun deleteSpot(spotId: String, plateId: String) = withContext(Dispatchers.IO) {
        tlcDao.deleteSpotById(spotId)
        recalculatePlateProgressInternal(plateId)
        syncToJsonPrefs()
    }

    suspend fun getSpotsForPlateOnce(plateId: String): List<TlcSpot> =
        withContext(Dispatchers.IO) {
            tlcDao.getSpotsForPlateOnce(plateId)
        }

    // -------------------------------------------------------------------------
    // Internal Helpers & JSON SharedPreferences Mirror
    // -------------------------------------------------------------------------

    private suspend fun getEarliestPlateSpotsForProfile(
        profileId: String,
        currentPlateId: String
    ): List<TlcSpot>? {
        val profilePlates = tlcDao.getPlatesForProfileOnce(profileId).sortedBy { it.timestamp }
        val earliestPlate = profilePlates.firstOrNull() ?: return null
        if (earliestPlate.id == currentPlateId) return null
        return tlcDao.getSpotsForPlateOnce(earliestPlate.id)
    }

    private suspend fun recalculatePlateProgressInternal(plateId: String) {
        val plate = tlcDao.getPlateById(plateId) ?: return
        val spots = tlcDao.getSpotsForPlateOnce(plateId)
        val earliestSpots = getEarliestPlateSpotsForProfile(plate.profileId, plateId)
        val analysis = TlcAnalyzerEngine.analyzePlateProgress(
            spots = spots,
            earliestPlateSpots = earliestSpots
        )
        val updatedPlate = plate.copy(
            estimatedProgressPercent = analysis.estimatedProgressPercent,
            progressStatus = analysis.progressStatus
        )
        tlcDao.upsertPlate(updatedPlate)
        touchProfileTimestamp(plate.profileId)
    }

    private suspend fun touchProfileTimestamp(profileId: String) {
        val profile = tlcDao.getProfileById(profileId) ?: return
        tlcDao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    /**
     * Mirrors all profiles, plates, and spots to SharedPreferences JSON (`tlc_profiles_prefs`)
     * so data is backed up identically to `ph_strip_profiles_prefs`.
     */
    suspend fun syncToJsonPrefs() = withContext(Dispatchers.IO) {
        try {
            val profiles = tlcDao.getAllProfilesOnce()
            val plates = tlcDao.getAllPlatesOnce()
            val spots = tlcDao.getAllSpotsOnce()

            val root = JSONObject()

            val profilesArr = JSONArray()
            profiles.forEach { p ->
                profilesArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("reactionName", p.reactionName)
                        put("solventSystem", p.solventSystem)
                        put("stationaryPhase", p.stationaryPhase.name)
                        put("notes", p.notes)
                        put("createdAt", p.createdAt)
                        put("updatedAt", p.updatedAt)
                    }
                )
            }
            root.put("profiles", profilesArr)

            val platesArr = JSONArray()
            plates.forEach { pl ->
                platesArr.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("profileId", pl.profileId)
                        put("timestamp", pl.timestamp)
                        put("timeLabel", pl.timeLabel)
                        put("imagePath", pl.imagePath)
                        put("baselineY", pl.baselineY.toDouble())
                        put("solventFrontY", pl.solventFrontY.toDouble())
                        put("notes", pl.notes)
                        if (pl.estimatedProgressPercent != null) {
                            put("estimatedProgressPercent", pl.estimatedProgressPercent)
                        } else {
                            put("estimatedProgressPercent", JSONObject.NULL)
                        }
                        put("progressStatus", pl.progressStatus)
                    }
                )
            }
            root.put("plates", platesArr)

            val spotsArr = JSONArray()
            spots.forEach { s ->
                spotsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("plateId", s.plateId)
                        put("x", s.x.toDouble())
                        put("y", s.y.toDouble())
                        put("radius", s.radius.toDouble())
                        put("name", s.name)
                        put("role", s.role.name)
                        put("lane", s.lane.name)
                        put("rfValue", s.rfValue.toDouble())
                        put("relativeIntensity", s.relativeIntensity.toDouble())
                    }
                )
            }
            root.put("spots", spotsArr)

            prefs.edit().putString(KEY_SAVED_TLC_JSON, root.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun restoreFromJsonPrefsIfAvailable(): Boolean {
        val raw = prefs.getString(KEY_SAVED_TLC_JSON, null)
        if (raw.isNullOrBlank()) return false
        return try {
            val root = JSONObject(raw)
            val profilesArr = root.optJSONArray("profiles") ?: JSONArray()
            val platesArr = root.optJSONArray("plates") ?: JSONArray()
            val spotsArr = root.optJSONArray("spots") ?: JSONArray()

            val loadedProfiles = mutableListOf<TlcReactionProfile>()
            for (i in 0 until profilesArr.length()) {
                val obj = profilesArr.getJSONObject(i)
                loadedProfiles.add(
                    TlcReactionProfile(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        reactionName = obj.optString("reactionName", "Reaction ${i + 1}"),
                        solventSystem = obj.optString("solventSystem", "Hexanes : EtOAc (7:3)"),
                        stationaryPhase = TlcStationaryPhase.fromNameOrDefault(obj.optString("stationaryPhase")),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val loadedPlates = mutableListOf<TlcPlateEntry>()
            for (i in 0 until platesArr.length()) {
                val obj = platesArr.getJSONObject(i)
                val estPct = if (obj.isNull("estimatedProgressPercent")) {
                    null
                } else {
                    obj.optInt("estimatedProgressPercent")
                }
                loadedPlates.add(
                    TlcPlateEntry(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        profileId = obj.optString("profileId", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        timeLabel = obj.optString("timeLabel", ""),
                        imagePath = obj.optString("imagePath", ""),
                        baselineY = obj.optDouble("baselineY", 0.85).toFloat(),
                        solventFrontY = obj.optDouble("solventFrontY", 0.15).toFloat(),
                        notes = obj.optString("notes", ""),
                        estimatedProgressPercent = estPct,
                        progressStatus = obj.optString("progressStatus", "0% (Not Started)")
                    )
                )
            }

            val loadedSpots = mutableListOf<TlcSpot>()
            for (i in 0 until spotsArr.length()) {
                val obj = spotsArr.getJSONObject(i)
                loadedSpots.add(
                    TlcSpot(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        plateId = obj.optString("plateId", ""),
                        x = obj.optDouble("x", 0.5).toFloat(),
                        y = obj.optDouble("y", 0.5).toFloat(),
                        radius = obj.optDouble("radius", 0.04).toFloat(),
                        name = obj.optString("name", "Spot ${i + 1}"),
                        role = TlcSpotRole.fromNameOrDefault(obj.optString("role")),
                        lane = TlcLane.fromNameOrDefault(obj.optString("lane")),
                        rfValue = obj.optDouble("rfValue", 0.0).toFloat(),
                        relativeIntensity = obj.optDouble("relativeIntensity", 0.5).toFloat()
                    )
                )
            }

            if (loadedProfiles.isNotEmpty()) {
                tlcDao.upsertProfiles(loadedProfiles)
            }
            if (loadedPlates.isNotEmpty()) {
                tlcDao.upsertPlates(loadedPlates)
            }
            if (loadedSpots.isNotEmpty()) {
                tlcDao.upsertSpots(loadedSpots)
            }
            loadedProfiles.isNotEmpty()
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    companion object {
        const val PREFS_NAME = "tlc_profiles_prefs"
        const val KEY_SAVED_TLC_JSON = "saved_tlc_profiles_json"
    }
}
