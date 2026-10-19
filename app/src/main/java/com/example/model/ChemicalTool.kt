package com.example.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.R
import java.util.UUID

enum class ToolCategory(val title: String) {
    ALL("All"),
    GLASSWARE("Glassware"),
    EQUIPMENT("Equipment"),
    ARROWS("Arrows & Signs"),
    STRUCTURES("Molecules"),
    SAFETY("Safety & Hazard"),
    TEXT("Formula & Labels")
}

sealed class ChemicalTool(
    val id: String,
    val name: String,
    val category: ToolCategory,
    val iconRes: Int? = null,
    val defaultText: String? = null
) {
    // --- Glassware (63 items) ---
    object InclinedTestTube : ChemicalTool("inclined_test_tube", "Inclined Tube", ToolCategory.GLASSWARE, R.drawable.flask)
    object DistillationAdapter : ChemicalTool("distillation_adapter", "Distillation Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object AdditionFunnelEqualizing : ChemicalTool("addition_funnel_equalizing", "Addition Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object UTubeJointed : ChemicalTool("u_tube_jointed", "Jointed U-Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ThreeWayAdapter : ChemicalTool("three_way_adapter", "3-Way Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DeanStarkTrap : ChemicalTool("dean_stark_trap", "Dean-Stark Trap", ToolCategory.GLASSWARE, R.drawable.condenser)
    object SideArmAdapter : ChemicalTool("side_arm_adapter", "Side-Arm Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object UTubeConnector : ChemicalTool("u_tube_connector", "U-Tube Connector", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ClaisenAdapterThreeNeck : ChemicalTool("claisen_adapter_three_neck", "3-Neck Claisen Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DeanStarkApparatus : ChemicalTool("dean_stark_apparatus", "Dean-Stark w/ Tap", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DroppingFunnelCylindrical : ChemicalTool("dropping_funnel_cylindrical", "Cylindrical Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object VacuumTakeOffShort : ChemicalTool("vacuum_take_off_short", "Short Vacuum Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object TShapeAdapter : ChemicalTool("t_shape_adapter", "T-Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ClaisenDistillationHead : ChemicalTool("claisen_distillation_head", "Claisen Head", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DistillationBridge : ChemicalTool("distillation_bridge", "Distillation Bridge", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ThreeNeckFlaskAngled : ChemicalTool("three_neck_flask_angled", "3-Neck Flask (Angled)", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object ThreeNeckFlaskVertical : ChemicalTool("three_neck_flask_vertical", "3-Neck Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object SchlenkFlask : ChemicalTool("schlenk_flask", "Schlenk Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object BuchnerVacuumFlask : ChemicalTool("buchner_vacuum_flask", "Vacuum Flask", ToolCategory.GLASSWARE, R.drawable.flask)
    object UDryingTube : ChemicalTool("u_drying_tube", "U-Drying Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DryingTubeSideArm : ChemicalTool("drying_tube_side_arm", "Side-Arm Drying Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object RetortSideArmFlask : ChemicalTool("retort_side_arm_flask", "Side-Arm Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object CowReceiverAdapter : ChemicalTool("cow_receiver_adapter", "Cow Receiver", ToolCategory.GLASSWARE, R.drawable.condenser)
    object GasSamplingBulb : ChemicalTool("gas_sampling_bulb", "Gas Sampling Bulb", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DrechselGasWashingBottle : ChemicalTool("drechsel_gas_washing_bottle", "Gas Washing Bottle", ToolCategory.GLASSWARE, R.drawable.flask)
    object PowderFunnel : ChemicalTool("powder_funnel", "Powder Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object BentAdapter75 : ChemicalTool("bent_adapter_75", "Bent Adapter (75°)", ToolCategory.GLASSWARE, R.drawable.condenser)
    object KjeldahlFlask : ChemicalTool("kjeldahl_flask", "Kjeldahl Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object SeparatoryFunnelPear : ChemicalTool("separatory_funnel_pear", "Separatory Funnel (Pear)", ToolCategory.GLASSWARE, R.drawable.funnel)
    object VacuumDesiccator : ChemicalTool("vacuum_desiccator", "Desiccator", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object BuchnerFunnel : ChemicalTool("buchner_funnel", "Buchner Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object RoundBottomFlask : ChemicalTool("round_bottom_flask", "Round Bottom Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object TwoNeckFlask : ChemicalTool("two_neck_flask", "2-Neck Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object ThreeNeckRoundFlask : ChemicalTool("three_neck_round_flask", "3-Neck Round Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object PearShapedFlask : ChemicalTool("pear_shaped_flask", "Pear-Shaped Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object LiebigCondenser : ChemicalTool("liebig_condenser", "Liebig Condenser", ToolCategory.GLASSWARE, R.drawable.condenser)
    object SeparatoryFunnel : ChemicalTool("separatory_funnel", "Separatory Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object VigreuxColumn : ChemicalTool("vigreux_column", "Vigreux Column", ToolCategory.GLASSWARE, R.drawable.condenser)
    object AllihnBulbCondenser : ChemicalTool("allihn_bulb_condenser", "Allihn Condenser", ToolCategory.GLASSWARE, R.drawable.condenser)
    object GrahamCoilCondenser : ChemicalTool("graham_coil_condenser", "Graham Condenser", ToolCategory.GLASSWARE, R.drawable.condenser)
    object SinteredGlassFunnel : ChemicalTool("sintered_glass_funnel", "Sintered Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object DryingTubeStraight : ChemicalTool("drying_tube_straight", "Straight Drying Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object VolumetricFlaskStoppered : ChemicalTool("volumetric_flask_stoppered", "Volumetric Flask", ToolCategory.GLASSWARE, R.drawable.flask)
    object BeakerWithLiquid : ChemicalTool("beaker_with_liquid", "Beaker", ToolCategory.GLASSWARE, R.drawable.flask)
    object EvaporatingDish : ChemicalTool("evaporating_dish", "Evaporating Dish", ToolCategory.GLASSWARE, R.drawable.mortar_pestle)
    object ErlenmeyerFlaskLiquid : ChemicalTool("erlenmeyer_flask_liquid", "Erlenmeyer Flask", ToolCategory.GLASSWARE, R.drawable.flask)
    object DroppingFunnelPressureEq : ChemicalTool("dropping_funnel_pressure_eq", "Pressure-Eq Funnel", ToolCategory.GLASSWARE, R.drawable.funnel)
    object ColdFingerCondenser : ChemicalTool("cold_finger_condenser", "Cold Finger", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ThreeNeckPearFlask : ChemicalTool("three_neck_pear_flask", "3-Neck Pear Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object StraightSideArmAdapter : ChemicalTool("straight_side_arm_adapter", "Side-Arm Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ChromatographyColumn : ChemicalTool("chromatography_column", "Chromatography Column", ToolCategory.GLASSWARE, R.drawable.condenser)
    object AirCondenserTube : ChemicalTool("air_condenser_tube", "Air Condenser", ToolCategory.GLASSWARE, R.drawable.condenser)
    object DryingTubeBulb : ChemicalTool("drying_tube_bulb", "Bulb Drying Tube", ToolCategory.GLASSWARE, R.drawable.condenser)
    object PasteurPipette : ChemicalTool("pasteur_pipette", "Pasteur Pipette", ToolCategory.GLASSWARE, R.drawable.thermometer)
    object ClaisenAdapter : ChemicalTool("claisen_adapter", "Claisen Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object FlatBottomFlask : ChemicalTool("flat_bottom_flask", "Flat Bottom Flask", ToolCategory.GLASSWARE, R.drawable.round_flask)
    object VacuumDistillationAdapter : ChemicalTool("vacuum_distillation_adapter", "Vacuum Take-Off Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)
    object ErlenmeyerFlaskStoppered : ChemicalTool("erlenmeyer_flask_stoppered", "Stoppered Erlenmeyer", ToolCategory.GLASSWARE, R.drawable.flask)
    object GraduatedCylinder : ChemicalTool("graduated_cylinder", "Graduated Cylinder", ToolCategory.GLASSWARE, R.drawable.flask)
    object PetriDish : ChemicalTool("petri_dish", "Petri Dish", ToolCategory.GLASSWARE, R.drawable.mortar_pestle)
    object Burette : ChemicalTool("burette", "Burette", ToolCategory.GLASSWARE, R.drawable.thermometer)
    object TestTube : ChemicalTool("test_tube", "Test Tube", ToolCategory.GLASSWARE, R.drawable.thermometer)
    object GasInletStopcockAdapter : ChemicalTool("gas_inlet_stopcock_adapter", "Stopcock Adapter", ToolCategory.GLASSWARE, R.drawable.condenser)

    // --- Lab Equipment (29 items) ---
    object DigitalBalance : ChemicalTool("digital_balance", "Digital Balance", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object RotaryEvaporator : ChemicalTool("rotary_evaporator", "Rotary Evaporator", ToolCategory.EQUIPMENT, R.drawable.condenser)
    object OverheadStirrer : ChemicalTool("overhead_stirrer", "Overhead Stirrer", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object VacuumPump : ChemicalTool("vacuum_pump", "Vacuum Pump", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object DryingOven : ChemicalTool("drying_oven", "Drying Oven", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object FumeHood : ChemicalTool("fume_hood", "Fume Hood", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object WellPlate96 : ChemicalTool("well_plate_96", "96-Well Plate", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object LabJack : ChemicalTool("lab_jack", "Lab Jack", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object GlassSyringe : ChemicalTool("glass_syringe", "Syringe", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object MiniCentrifuge : ChemicalTool("mini_centrifuge", "Mini Centrifuge", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object HotplateMagneticStirrer : ChemicalTool("hotplate_magnetic_stirrer", "Hotplate Stirrer", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object BunsenTripodStand : ChemicalTool("bunsen_tripod_stand", "Tripod Stand", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object MortarAndPestle : ChemicalTool("mortar_and_pestle", "Mortar & Pestle", ToolCategory.EQUIPMENT, R.drawable.mortar_pestle)
    object LabSpoonSpatula : ChemicalTool("lab_spoon_spatula", "Lab Spoon", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object DoubleEndedSpatula : ChemicalTool("double_ended_spatula", "Spatula", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object TestTubeRack : ChemicalTool("test_tube_rack", "Test Tube Rack", ToolCategory.EQUIPMENT, R.drawable.spirit_lamp)
    object TestTubeBrush : ChemicalTool("test_tube_brush", "Tube Brush", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object WashBottle : ChemicalTool("wash_bottle", "Wash Bottle", ToolCategory.EQUIPMENT, R.drawable.flask)
    object Micropipette : ChemicalTool("micropipette", "Micropipette", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object PleatedFilterPaper : ChemicalTool("pleated_filter_paper", "Filter Paper", ToolCategory.EQUIPMENT, R.drawable.funnel)
    object DoubleBuretteClamp : ChemicalTool("double_burette_clamp", "Burette Clamp", ToolCategory.EQUIPMENT, R.drawable.condenser)
    object IronSupportRing : ChemicalTool("iron_support_ring", "Support Ring", ToolCategory.EQUIPMENT, R.drawable.condenser)
    object RetortRingStand : ChemicalTool("retort_ring_stand", "Retort Stand", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object MercuryThermometer : ChemicalTool("mercury_thermometer", "Thermometer (Hg)", ToolCategory.EQUIPMENT, R.drawable.thermometer)
    object RubberFilterAdapter : ChemicalTool("rubber_filter_adapter", "Filter Adapter Cone", ToolCategory.EQUIPMENT, R.drawable.funnel)
    object MicrocentrifugeTube : ChemicalTool("microcentrifuge_tube", "Eppendorf Tube", ToolCategory.EQUIPMENT, R.drawable.funnel)
    object RubberStopperSolid : ChemicalTool("rubber_stopper_solid", "Rubber Stopper", ToolCategory.EQUIPMENT, R.drawable.funnel)
    object RubberStopperOneHole : ChemicalTool("rubber_stopper_one_hole", "1-Hole Stopper", ToolCategory.EQUIPMENT, R.drawable.funnel)
    object AlcoholThermometer : ChemicalTool("alcohol_thermometer", "Thermometer", ToolCategory.EQUIPMENT, R.drawable.thermometer)

    // Reaction Arrows & Math Signs (Vector XML)
    object ArrowRight : ChemicalTool("arrow_right", "Reaction Arrow (→)", ToolCategory.ARROWS, R.drawable.arrow)
    object Equilibrium : ChemicalTool("equilibrium", "Equilibrium (⇌)", ToolCategory.ARROWS, R.drawable.equilibrium_arrow)
    object CurvedArrow : ChemicalTool("curved_arrow", "Curved Arrow (↷)", ToolCategory.ARROWS, R.drawable.curved_arrow)
    object PlusSign : ChemicalTool("plus_sign", "Plus Sign (+)", ToolCategory.ARROWS, R.drawable.plus_sign)
    object HeatDelta : ChemicalTool("heat_delta", "Heat Symbol (Δ)", ToolCategory.ARROWS, R.drawable.heat_delta)

    // Molecular Structures & Safety (Vector XML)
    object Benzene : ChemicalTool("benzene", "Benzene Ring", ToolCategory.STRUCTURES, R.drawable.benzene)
    object Molecule : ChemicalTool("molecule", "Molecule Bond", ToolCategory.STRUCTURES, R.drawable.molecule)
    object Hazard : ChemicalTool("hazard", "Hazard Diamond", ToolCategory.SAFETY, R.drawable.hazard)

    // Custom Chemical Formula / Text Tool
    object TextFormula : ChemicalTool("text_formula", "Formula / Label", ToolCategory.TEXT, null, "H₂O")

    companion object {
        val ALL_TOOLS = listOf(
            InclinedTestTube,
            DistillationAdapter,
            AdditionFunnelEqualizing,
            UTubeJointed,
            ThreeWayAdapter,
            DeanStarkTrap,
            SideArmAdapter,
            UTubeConnector,
            ClaisenAdapterThreeNeck,
            DeanStarkApparatus,
            DroppingFunnelCylindrical,
            VacuumTakeOffShort,
            TShapeAdapter,
            ClaisenDistillationHead,
            DistillationBridge,
            ThreeNeckFlaskAngled,
            ThreeNeckFlaskVertical,
            SchlenkFlask,
            BuchnerVacuumFlask,
            UDryingTube,
            DryingTubeSideArm,
            RetortSideArmFlask,
            CowReceiverAdapter,
            GasSamplingBulb,
            DrechselGasWashingBottle,
            PowderFunnel,
            BentAdapter75,
            KjeldahlFlask,
            SeparatoryFunnelPear,
            VacuumDesiccator,
            BuchnerFunnel,
            RoundBottomFlask,
            TwoNeckFlask,
            ThreeNeckRoundFlask,
            PearShapedFlask,
            LiebigCondenser,
            SeparatoryFunnel,
            VigreuxColumn,
            AllihnBulbCondenser,
            GrahamCoilCondenser,
            SinteredGlassFunnel,
            DryingTubeStraight,
            VolumetricFlaskStoppered,
            BeakerWithLiquid,
            EvaporatingDish,
            ErlenmeyerFlaskLiquid,
            DroppingFunnelPressureEq,
            ColdFingerCondenser,
            ThreeNeckPearFlask,
            StraightSideArmAdapter,
            ChromatographyColumn,
            AirCondenserTube,
            DryingTubeBulb,
            PasteurPipette,
            ClaisenAdapter,
            FlatBottomFlask,
            VacuumDistillationAdapter,
            ErlenmeyerFlaskStoppered,
            GraduatedCylinder,
            PetriDish,
            Burette,
            TestTube,
            GasInletStopcockAdapter,
            DigitalBalance,
            RotaryEvaporator,
            OverheadStirrer,
            VacuumPump,
            DryingOven,
            FumeHood,
            WellPlate96,
            LabJack,
            GlassSyringe,
            MiniCentrifuge,
            HotplateMagneticStirrer,
            BunsenTripodStand,
            MortarAndPestle,
            LabSpoonSpatula,
            DoubleEndedSpatula,
            TestTubeRack,
            TestTubeBrush,
            WashBottle,
            Micropipette,
            PleatedFilterPaper,
            DoubleBuretteClamp,
            IronSupportRing,
            RetortRingStand,
            MercuryThermometer,
            RubberFilterAdapter,
            MicrocentrifugeTube,
            RubberStopperSolid,
            RubberStopperOneHole,
            AlcoholThermometer,
            ArrowRight,
            Equilibrium,
            CurvedArrow,
            PlusSign,
            HeatDelta,
            Benzene,
            Molecule,
            Hazard,
            TextFormula
        )
    }
}

data class Sticker(
    val id: String = UUID.randomUUID().toString(),
    val tool: ChemicalTool,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val customText: String = "",
    val tintColor: Color? = null,
    val isFlippedHorizontally: Boolean = false,
    val alpha: Float = 1f,
    val arrowLength: Float = 140f,
    val curvature: Float = 50f
) {
    val offsetX: Float get() = x
    val offsetY: Float get() = y
    val isArrow: Boolean get() = tool == ChemicalTool.ArrowRight || tool.id == "arrow_right"
    val isCurvedArrow: Boolean get() = tool == ChemicalTool.CurvedArrow || tool.id == "curved_arrow"
    val isAnyArrow: Boolean get() = isArrow || isCurvedArrow

    // Arrow coordinate helpers: start point (x1, y1) and end point (x2, y2)
    val startX: Float get() = x
    val startY: Float get() = y
    val startPoint: Offset get() = Offset(x, y)
    val endPoint: Offset
        get() {
            val rad = Math.toRadians(rotation.toDouble())
            val effLength = arrowLength * (if (isFlippedHorizontally) -1f else 1f)
            return Offset(
                x = (x + effLength * kotlin.math.cos(rad)).toFloat(),
                y = (y + effLength * kotlin.math.sin(rad)).toFloat()
            )
        }
    val endX: Float get() = endPoint.x
    val endY: Float get() = endPoint.y

    constructor(
        tool: ChemicalTool,
        offsetX: Float,
        offsetY: Float,
        id: String = UUID.randomUUID().toString(),
        scale: Float = 1.0f,
        rotation: Float = 0f,
        customText: String = "",
        tintColor: Color? = null,
        isFlippedHorizontally: Boolean = false,
        alpha: Float = 1f,
        arrowLength: Float = 140f,
        curvature: Float = 50f
    ) : this(
        id = id,
        tool = tool,
        x = offsetX,
        y = offsetY,
        scale = scale,
        rotation = rotation,
        customText = customText,
        tintColor = tintColor,
        isFlippedHorizontally = isFlippedHorizontally,
        alpha = alpha,
        arrowLength = arrowLength,
        curvature = curvature
    )

    companion object {
        fun createArrow(
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            customText: String = "",
            tintColor: Color? = null,
            alpha: Float = 1f
        ): Sticker {
            val dx = endX - startX
            val dy = endY - startY
            val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceIn(50f, 800f)
            val angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
            return Sticker(
                tool = ChemicalTool.ArrowRight,
                x = startX,
                y = startY,
                rotation = angleDeg,
                arrowLength = length,
                customText = customText,
                tintColor = tintColor,
                alpha = alpha
            )
        }

        fun createCurvedArrow(
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            curvature: Float = 50f,
            customText: String = "",
            tintColor: Color? = null,
            alpha: Float = 1f
        ): Sticker {
            val dx = endX - startX
            val dy = endY - startY
            val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceIn(50f, 800f)
            val angleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
            return Sticker(
                tool = ChemicalTool.CurvedArrow,
                x = startX,
                y = startY,
                rotation = angleDeg,
                arrowLength = length,
                curvature = curvature,
                customText = customText,
                tintColor = tintColor,
                alpha = alpha
            )
        }
    }
}

data class SchematicItem(
    val id: String = UUID.randomUUID().toString(),
    val tool: ChemicalTool,
    val position: Offset = Offset.Zero,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val customText: String = "",
    val tintColor: Color? = null,
    val isFlippedHorizontally: Boolean = false,
    val alpha: Float = 1f,
    val arrowLength: Float = 140f,
    val curvature: Float = 50f
) {
    val isArrow: Boolean get() = tool == ChemicalTool.ArrowRight || tool.id == "arrow_right"
    val isCurvedArrow: Boolean get() = tool == ChemicalTool.CurvedArrow || tool.id == "curved_arrow"
    val isAnyArrow: Boolean get() = isArrow || isCurvedArrow
}
