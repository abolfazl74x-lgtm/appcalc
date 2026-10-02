package com.example.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.ui.calculators.multitimer.TimerEntity
import com.example.ui.calculators.multitimer.TimerDao
import com.example.ui.calculators.phstrip.PhCalibrationDao
import com.example.ui.calculators.phstrip.PhReferenceEntity
import com.example.ui.calculators.phstrip.PhReferenceTypeConverters
import com.example.data.db.MindMapWorkflowEntity
import com.example.data.db.MindMapWorkflowDao
import com.example.data.db.WorkflowNodeTypeConverters
import com.example.data.references.ScientificReferenceEntity
import com.example.data.references.ScientificReferenceDao
import com.example.data.references.FolderEntity
import com.example.data.references.PaperEntity
import com.example.data.references.PageFtsEntity
import com.example.data.references.ReferenceDao
import com.example.data.calctape.CalcTapeEntity
import com.example.data.calctape.CalcTapeConverters
import com.example.data.calctape.CalcTapeDao

@Database(entities = [
    LabNote::class, 
    PhReferenceEntity::class, 
    LabTask::class, 
    ChemicalSafetyInfo::class, 
    WorkflowStage::class, 
    TimerEntity::class, 
    LuxMeasurementEntity::class, 
    VoicePairLogEntity::class, 
    OfflineSdsEntity::class, 
    MindMapWorkflowEntity::class,
    WorkflowProject::class,
    ColorMeasurementEntity::class,
    ScientificReferenceEntity::class,
    FolderEntity::class,
    PaperEntity::class,
    PageFtsEntity::class,
    CalcTapeEntity::class
], version = 19, exportSchema = false)
@TypeConverters(NoteBlockConverters::class, PhReferenceTypeConverters::class, SafetyConverters::class, TimerConverters::class, WorkflowNodeTypeConverters::class, WorkflowTypeConverters::class, CalcTapeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun labNoteDao(): LabNoteDao
    abstract fun phCalibrationDao(): PhCalibrationDao
    abstract fun labTaskDao(): LabTaskDao
    abstract fun chemicalSafetyDao(): ChemicalSafetyDao
    abstract fun workflowStageDao(): WorkflowStageDao
    abstract fun timerDao(): TimerDao
    abstract fun luxMeasurementDao(): LuxMeasurementDao
    abstract fun voicePairLogDao(): VoicePairLogDao
    abstract fun sdsDao(): SdsDao
    abstract fun mindMapWorkflowDao(): MindMapWorkflowDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun colorMeasurementDao(): ColorMeasurementDao
    abstract fun scientificReferenceDao(): ScientificReferenceDao
    abstract fun referenceDao(): ReferenceDao
    abstract fun calcTapeDao(): CalcTapeDao
}
