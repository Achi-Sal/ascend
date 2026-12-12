package com.ascend.fitness.domain

import com.ascend.fitness.domain.Equipment.BAND
import com.ascend.fitness.domain.Equipment.BARBELL
import com.ascend.fitness.domain.Equipment.BODYWEIGHT
import com.ascend.fitness.domain.Equipment.CABLE
import com.ascend.fitness.domain.Equipment.CARDIO
import com.ascend.fitness.domain.Equipment.DUMBBELL
import com.ascend.fitness.domain.Equipment.KETTLEBELL
import com.ascend.fitness.domain.Equipment.MACHINE
import com.ascend.fitness.domain.Muscle.ABS
import com.ascend.fitness.domain.Muscle.ADDUCTORS
import com.ascend.fitness.domain.Muscle.BICEPS
import com.ascend.fitness.domain.Muscle.CALVES
import com.ascend.fitness.domain.Muscle.CHEST
import com.ascend.fitness.domain.Muscle.FOREARMS
import com.ascend.fitness.domain.Muscle.FRONT_DELTS
import com.ascend.fitness.domain.Muscle.GLUTES
import com.ascend.fitness.domain.Muscle.HAMSTRINGS
import com.ascend.fitness.domain.Muscle.LATS
import com.ascend.fitness.domain.Muscle.LOWER_BACK
import com.ascend.fitness.domain.Muscle.OBLIQUES
import com.ascend.fitness.domain.Muscle.QUADS
import com.ascend.fitness.domain.Muscle.REAR_DELTS
import com.ascend.fitness.domain.Muscle.SIDE_DELTS
import com.ascend.fitness.domain.Muscle.TRAPS
import com.ascend.fitness.domain.Muscle.TRICEPS
import com.ascend.fitness.domain.Muscle.UPPER_BACK
import com.ascend.fitness.domain.Tracking.BODYWEIGHT_REPS
import com.ascend.fitness.domain.Tracking.DISTANCE_TIME
import com.ascend.fitness.domain.Tracking.DURATION

/**
 * Built-in exercise catalogue. Muscle roles are taken from EMG and MRI
 * hypertrophy studies where they exist (the `source` field) and from
 * standard functional anatomy otherwise. Full references: docs/RESEARCH.md.
 */
object ExerciseLibrary {

    private const val RR2020 = "Rodríguez-Ridao et al. 2020, IJERPH (bench inclination EMG)"
    private const val CAL2015 = "Calatayud et al. 2015, JSCR (push-up vs bench press)"
    private const val COR2020 = "Coratella et al. 2020, IJERPH (lateral/front raise EMG)"
    private const val SF2013 = "Saeterbakken & Fimland 2013, JSCR (shoulder press EMG)"
    private const val YOU2010 = "Youdas et al. 2010, JSCR (pull-up/chin-up EMG)"
    private const val LUS2010 = "Lusk et al. 2010 & Andersen et al. 2014, JSCR (pulldown grips)"
    private const val FEN2009 = "Fenwick, Brown & McGill 2009, JSCR (rowing EMG)"
    private const val AND2018 = "Andersen et al. 2018, JSCR (deadlift/hex bar/hip thrust EMG)"
    private const val CON2015 = "Contreras et al. 2015, J Appl Biomech (hip thrust vs squat)"
    private const val KUB2019 = "Kubo et al. 2019, Eur J Appl Physiol (squat depth, MRI)"
    private const val MAE2021 = "Maeo et al. 2021, MSSE (seated vs prone leg curl, MRI)"
    private const val MAE2023 = "Maeo et al. 2023, Eur J Sport Sci (overhead triceps, MRI)"
    private const val KIN2023 = "Kinoshita et al. 2023, Front Physiol (calf raise, MRI)"
    private const val COR2023 = "Coratella et al. 2023, Sports (curl grip EMG)"
    private const val MAR2018 = "Marcolin et al. 2018, PeerJ (curl variants EMG)"
    private const val ESC2006 = "Escamilla et al. 2006, Phys Ther (abdominal exercise EMG)"

    private fun ex(
        id: String, name: String, primary: List<Muscle>, secondary: List<Muscle> = emptyList(),
        equipment: Equipment, tracking: Tracking = Tracking.WEIGHT_REPS, rating: Int = 3,
        note: String? = null, source: String? = null,
    ) = Exercise(id, name, primary, secondary, equipment, tracking, rating, note, source)

    val all: List<Exercise> = listOf(
        // ───────────── CHEST ─────────────
        ex("bench_press", "Bench Press (Barbell)", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), BARBELL, rating = 5,
            note = "Flat bench gives the highest mid/lower pec activity; pec and front-delt EMG are similar at 0°.", source = RR2020),
        ex("incline_bench_press", "Incline Bench Press (Barbell)", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), BARBELL, rating = 5,
            note = "A ~30° incline maximises upper (clavicular) pec activity. Above 45° the load shifts to the front delts.", source = RR2020),
        ex("db_bench_press", "Bench Press (Dumbbell)", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), DUMBBELL, rating = 4),
        ex("incline_db_press", "Incline Press (Dumbbell)", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), DUMBBELL, rating = 5,
            note = "Keep the bench near 30° to bias the upper chest.", source = RR2020),
        ex("decline_bench_press", "Decline Bench Press", listOf(CHEST), listOf(TRICEPS, FRONT_DELTS), BARBELL, rating = 3),
        ex("machine_chest_press", "Chest Press (Machine)", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS), MACHINE, rating = 4),
        ex("push_up", "Push-Up", listOf(CHEST), listOf(FRONT_DELTS, TRICEPS, ABS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4,
            note = "At matched muscle activity, loaded push-ups produced strength gains similar to the bench press.", source = CAL2015),
        ex("chest_dip", "Dip (Chest)", listOf(CHEST, TRICEPS), listOf(FRONT_DELTS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4),
        ex("db_fly", "Fly (Dumbbell)", listOf(CHEST), listOf(FRONT_DELTS), DUMBBELL, rating = 3),
        ex("cable_fly", "Cable Fly / Crossover", listOf(CHEST), listOf(FRONT_DELTS), CABLE, rating = 4),
        ex("pec_deck", "Pec Deck", listOf(CHEST), listOf(FRONT_DELTS), MACHINE, rating = 4),

        // ───────────── SHOULDERS ─────────────
        ex("overhead_press", "Overhead Press (Barbell)", listOf(FRONT_DELTS), listOf(SIDE_DELTS, TRICEPS, TRAPS), BARBELL, rating = 5,
            note = "Standing variants produce more deltoid activity than seated ones because of the extra stability demand.", source = SF2013),
        ex("db_shoulder_press", "Shoulder Press (Dumbbell)", listOf(FRONT_DELTS), listOf(SIDE_DELTS, TRICEPS), DUMBBELL, rating = 5,
            note = "Dumbbells gave ~11–15% more front-delt EMG than a barbell.", source = SF2013),
        ex("machine_shoulder_press", "Shoulder Press (Machine)", listOf(FRONT_DELTS), listOf(SIDE_DELTS, TRICEPS), MACHINE, rating = 4),
        ex("arnold_press", "Arnold Press", listOf(FRONT_DELTS), listOf(SIDE_DELTS, TRICEPS), DUMBBELL, rating = 4),
        ex("lateral_raise", "Lateral Raise (Dumbbell)", listOf(SIDE_DELTS), listOf(TRAPS), DUMBBELL, rating = 5,
            note = "A neutral humerus gave the highest side-delt EMG. Rotating the arm inward shifts work to the rear delts and upper traps.", source = COR2020),
        ex("cable_lateral_raise", "Lateral Raise (Cable)", listOf(SIDE_DELTS), listOf(TRAPS), CABLE, rating = 5),
        ex("machine_lateral_raise", "Lateral Raise (Machine)", listOf(SIDE_DELTS), listOf(TRAPS), MACHINE, rating = 4),
        ex("front_raise", "Front Raise", listOf(FRONT_DELTS), listOf(CHEST), DUMBBELL, rating = 3,
            note = "Mainly front delt with substantial upper-pec involvement.", source = COR2020),
        ex("upright_row", "Upright Row", listOf(SIDE_DELTS, TRAPS), listOf(FRONT_DELTS, BICEPS), BARBELL, rating = 3),
        ex("rear_delt_fly", "Rear Delt Fly (Dumbbell)", listOf(REAR_DELTS), listOf(UPPER_BACK, TRAPS), DUMBBELL, rating = 4),
        ex("reverse_pec_deck", "Reverse Pec Deck", listOf(REAR_DELTS), listOf(UPPER_BACK), MACHINE, rating = 5),
        ex("face_pull", "Face Pull", listOf(REAR_DELTS), listOf(UPPER_BACK, TRAPS), CABLE, rating = 4),

        // ───────────── BACK ─────────────
        ex("pull_up", "Pull-Up", listOf(LATS), listOf(BICEPS, UPPER_BACK, FOREARMS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 5,
            note = "Lats 117–130% MVIC, biceps 78–96%, lower traps 45–56%. Pronated grip recruits more lower trap than a chin-up.", source = YOU2010),
        ex("chin_up", "Chin-Up", listOf(LATS, BICEPS), listOf(UPPER_BACK, FOREARMS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 5,
            note = "Supinated grip: significantly more biceps and pec activity than the pull-up.", source = YOU2010),
        ex("lat_pulldown", "Lat Pulldown", listOf(LATS), listOf(BICEPS, UPPER_BACK), CABLE, rating = 5,
            note = "Pronated grip gave more lat activity than supinated. Grip width between 1× and 2× shoulder width made little difference.", source = LUS2010),
        ex("close_grip_pulldown", "Close-Grip Pulldown", listOf(LATS), listOf(BICEPS, UPPER_BACK), CABLE, rating = 4),
        ex("barbell_row", "Bent-Over Row (Barbell)", listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS, LOWER_BACK), BARBELL, rating = 5,
            note = "High, symmetric activation from upper to lower back, but the highest lumbar load of the rows tested.", source = FEN2009),
        ex("db_row", "One-Arm Row (Dumbbell)", listOf(LATS, UPPER_BACK), listOf(REAR_DELTS, BICEPS), DUMBBELL, rating = 4),
        ex("cable_row", "Seated Cable Row", listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS), CABLE, rating = 4),
        ex("t_bar_row", "T-Bar Row", listOf(UPPER_BACK, LATS), listOf(REAR_DELTS, BICEPS, LOWER_BACK), BARBELL, rating = 4),
        ex("chest_supported_row", "Chest-Supported Row", listOf(UPPER_BACK), listOf(LATS, REAR_DELTS, BICEPS), MACHINE, rating = 5),
        ex("inverted_row", "Inverted Row", listOf(UPPER_BACK, LATS), listOf(BICEPS, REAR_DELTS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4,
            note = "Highest lat and upper-back activation of the rows tested, with the lowest spine load.", source = FEN2009),
        ex("straight_arm_pulldown", "Straight-Arm Pulldown", listOf(LATS), listOf(TRICEPS), CABLE, rating = 3),
        ex("barbell_shrug", "Shrug (Barbell)", listOf(TRAPS), listOf(FOREARMS), BARBELL, rating = 5),
        ex("db_shrug", "Shrug (Dumbbell)", listOf(TRAPS), listOf(FOREARMS), DUMBBELL, rating = 5),
        ex("back_extension", "Back Extension", listOf(LOWER_BACK), listOf(GLUTES, HAMSTRINGS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4),
        ex("deadlift", "Deadlift (Conventional)", listOf(GLUTES, HAMSTRINGS, LOWER_BACK), listOf(QUADS, ADDUCTORS, TRAPS, FOREARMS), BARBELL, rating = 5,
            note = "Higher hamstring (biceps femoris) activity than the hex-bar deadlift or hip thrust. Erector activity was similar across all three.", source = AND2018),
        ex("good_morning", "Good Morning", listOf(HAMSTRINGS, LOWER_BACK), listOf(GLUTES), BARBELL, rating = 3),

        // ───────────── ARMS ─────────────
        ex("barbell_curl", "Curl (Barbell)", listOf(BICEPS), listOf(FOREARMS), BARBELL, rating = 4),
        ex("ez_curl", "Curl (EZ-Bar)", listOf(BICEPS), listOf(FOREARMS), BARBELL, rating = 5,
            note = "More biceps and brachioradialis activity than dumbbell curls.", source = MAR2018),
        ex("db_curl", "Curl (Dumbbell)", listOf(BICEPS), listOf(FOREARMS), DUMBBELL, rating = 4,
            note = "A supinated grip gives the most biceps activity; pronated and neutral grips shift work to the brachioradialis.", source = COR2023),
        ex("hammer_curl", "Hammer Curl", listOf(BICEPS), listOf(FOREARMS), DUMBBELL, rating = 4,
            note = "The neutral grip trains the brachialis and brachioradialis alongside the biceps.", source = COR2023),
        ex("preacher_curl", "Preacher Curl", listOf(BICEPS), listOf(FOREARMS), MACHINE, rating = 4),
        ex("incline_db_curl", "Incline Curl (Dumbbell)", listOf(BICEPS), listOf(FOREARMS), DUMBBELL, rating = 4),
        ex("cable_curl", "Curl (Cable)", listOf(BICEPS), listOf(FOREARMS), CABLE, rating = 4),
        ex("reverse_curl", "Reverse Curl", listOf(FOREARMS), listOf(BICEPS), BARBELL, rating = 4),
        ex("wrist_curl", "Wrist Curl", listOf(FOREARMS), emptyList(), DUMBBELL, rating = 4),
        ex("reverse_wrist_curl", "Reverse Wrist Curl", listOf(FOREARMS), emptyList(), DUMBBELL, rating = 3),
        ex("farmer_carry", "Farmer's Carry", listOf(FOREARMS, TRAPS), listOf(ABS, OBLIQUES), DUMBBELL, DURATION, rating = 4),
        ex("dead_hang", "Dead Hang", listOf(FOREARMS), listOf(LATS), BODYWEIGHT, DURATION, rating = 3),
        ex("triceps_pushdown", "Triceps Pushdown", listOf(TRICEPS), emptyList(), CABLE, rating = 4),
        ex("overhead_triceps_ext", "Overhead Triceps Extension", listOf(TRICEPS), emptyList(), CABLE, rating = 5,
            note = "~1.4× more total triceps growth (1.5× in the long head) than pushdown-style extensions, even with lighter loads.", source = MAE2023),
        ex("skull_crusher", "Skull Crusher", listOf(TRICEPS), emptyList(), BARBELL, rating = 4),
        ex("close_grip_bench", "Close-Grip Bench Press", listOf(TRICEPS, CHEST), listOf(FRONT_DELTS), BARBELL, rating = 4),
        ex("bench_dip", "Bench Dip", listOf(TRICEPS), listOf(CHEST, FRONT_DELTS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("diamond_push_up", "Diamond Push-Up", listOf(TRICEPS, CHEST), listOf(FRONT_DELTS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4),
        ex("triceps_kickback", "Triceps Kickback", listOf(TRICEPS), emptyList(), DUMBBELL, rating = 3),

        // ───────────── LEGS ─────────────
        ex("back_squat", "Back Squat", listOf(QUADS, GLUTES), listOf(ADDUCTORS, LOWER_BACK), BARBELL, rating = 5,
            note = "In MRI, full squats grew the vasti, adductors and glutes but not the hamstrings or rectus femoris, so hamstrings need their own work.", source = KUB2019),
        ex("front_squat", "Front Squat", listOf(QUADS), listOf(GLUTES, ADDUCTORS, UPPER_BACK), BARBELL, rating = 5),
        ex("goblet_squat", "Goblet Squat", listOf(QUADS), listOf(GLUTES, ADDUCTORS), DUMBBELL, rating = 4),
        ex("hack_squat", "Hack Squat", listOf(QUADS), listOf(GLUTES, ADDUCTORS), MACHINE, rating = 5),
        ex("leg_press", "Leg Press", listOf(QUADS), listOf(GLUTES, ADDUCTORS), MACHINE, rating = 4),
        ex("bulgarian_split_squat", "Bulgarian Split Squat", listOf(QUADS, GLUTES), listOf(ADDUCTORS), DUMBBELL, rating = 5),
        ex("lunge", "Lunge / Walking Lunge", listOf(QUADS, GLUTES), listOf(ADDUCTORS), DUMBBELL, rating = 4),
        ex("step_up", "Step-Up", listOf(QUADS, GLUTES), listOf(ADDUCTORS), DUMBBELL, rating = 3),
        ex("leg_extension", "Leg Extension", listOf(QUADS), emptyList(), MACHINE, rating = 4,
            note = "Isolates the quadriceps, including the rectus femoris that squats under-develop.", source = KUB2019),
        ex("sissy_squat", "Sissy Squat", listOf(QUADS), emptyList(), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("romanian_deadlift", "Romanian Deadlift", listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, ADDUCTORS, FOREARMS), BARBELL, rating = 5),
        ex("stiff_leg_deadlift", "Stiff-Leg Deadlift", listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, FOREARMS), BARBELL, rating = 4),
        ex("seated_leg_curl", "Seated Leg Curl", listOf(HAMSTRINGS), listOf(CALVES), MACHINE, rating = 5,
            note = "Seated curls (hip flexed, hamstrings lengthened) grew the hamstrings +14% vs +9% for lying curls in 12 weeks.", source = MAE2021),
        ex("lying_leg_curl", "Lying Leg Curl", listOf(HAMSTRINGS), listOf(CALVES), MACHINE, rating = 4, source = MAE2021),
        ex("nordic_curl", "Nordic Hamstring Curl", listOf(HAMSTRINGS), listOf(CALVES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4),
        ex("hip_thrust", "Hip Thrust (Barbell)", listOf(GLUTES), listOf(HAMSTRINGS, QUADS), BARBELL, rating = 5,
            note = "Much higher glute (69% vs 29% mean) and hamstring activity than the back squat at 10RM loads.", source = CON2015),
        ex("glute_bridge", "Glute Bridge", listOf(GLUTES), listOf(HAMSTRINGS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("cable_kickback", "Glute Kickback (Cable)", listOf(GLUTES), listOf(HAMSTRINGS), CABLE, rating = 3),
        ex("hip_abduction", "Hip Abduction (Machine)", listOf(GLUTES), emptyList(), MACHINE, rating = 3,
            note = "Targets the gluteus medius and minimus (the abductors), tracked under Glutes."),
        ex("hip_adduction", "Hip Adduction (Machine)", listOf(ADDUCTORS), emptyList(), MACHINE, rating = 4),
        ex("copenhagen_plank", "Copenhagen Plank", listOf(ADDUCTORS), listOf(OBLIQUES), BODYWEIGHT, DURATION, rating = 4),
        ex("sumo_deadlift", "Sumo Deadlift", listOf(GLUTES, QUADS, ADDUCTORS), listOf(HAMSTRINGS, LOWER_BACK, TRAPS, FOREARMS), BARBELL, rating = 4),
        ex("hex_bar_deadlift", "Hex Bar Deadlift", listOf(QUADS, GLUTES), listOf(HAMSTRINGS, LOWER_BACK, TRAPS, FOREARMS), BARBELL, rating = 4,
            note = "28% less hamstring activity than the conventional deadlift, with more quad involvement.", source = AND2018),
        ex("kettlebell_swing", "Kettlebell Swing", listOf(GLUTES, HAMSTRINGS), listOf(LOWER_BACK, FOREARMS), KETTLEBELL, rating = 3),
        ex("standing_calf_raise", "Standing Calf Raise", listOf(CALVES), emptyList(), MACHINE, rating = 5,
            note = "Knee straight lengthens the gastrocnemius: whole triceps surae grew 5.6% vs 2.1% for seated raises.", source = KIN2023),
        ex("seated_calf_raise", "Seated Calf Raise", listOf(CALVES), emptyList(), MACHINE, rating = 3,
            note = "Bent knee mostly trains the soleus. The gastrocnemius barely grew.", source = KIN2023),
        ex("leg_press_calf_raise", "Calf Press (Leg Press)", listOf(CALVES), emptyList(), MACHINE, rating = 4),

        // ───────────── CORE ─────────────
        ex("crunch", "Crunch", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("cable_crunch", "Cable Crunch", listOf(ABS), listOf(OBLIQUES), CABLE, rating = 4),
        ex("hanging_leg_raise", "Hanging Leg Raise", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 5,
            note = "Hanging knee/leg raises were among the highest for rectus abdominis and external oblique activity.", source = ESC2006),
        ex("hanging_knee_raise", "Hanging Knee Raise", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4, source = ESC2006),
        ex("ab_wheel", "Ab Wheel Rollout", listOf(ABS), listOf(OBLIQUES, LATS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 5,
            note = "Roll-outs gave top-tier abdominal, oblique and lat activity.", source = ESC2006),
        ex("reverse_crunch", "Reverse Crunch (Incline)", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 4, source = ESC2006),
        ex("sit_up", "Sit-Up", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("plank", "Plank", listOf(ABS), listOf(OBLIQUES), BODYWEIGHT, DURATION, rating = 3),
        ex("side_plank", "Side Plank", listOf(OBLIQUES), listOf(ABS), BODYWEIGHT, DURATION, rating = 4),
        ex("russian_twist", "Russian Twist", listOf(OBLIQUES), listOf(ABS), BODYWEIGHT, BODYWEIGHT_REPS, rating = 3),
        ex("cable_woodchop", "Cable Woodchop", listOf(OBLIQUES), listOf(ABS), CABLE, rating = 4),
        ex("pallof_press", "Pallof Press", listOf(OBLIQUES), listOf(ABS), BAND, rating = 3),

        // ───────────── CARDIO (endurance only) ─────────────
        ex("run", "Running", emptyList(), emptyList(), CARDIO, DISTANCE_TIME, rating = 3),
        ex("cycle", "Cycling", emptyList(), emptyList(), CARDIO, DISTANCE_TIME, rating = 3),
        ex("row_erg", "Rowing Machine", emptyList(), emptyList(), CARDIO, DISTANCE_TIME, rating = 3),
        ex("swim", "Swimming", emptyList(), emptyList(), CARDIO, DISTANCE_TIME, rating = 3),
        ex("walk", "Walking / Hiking", emptyList(), emptyList(), CARDIO, DISTANCE_TIME, rating = 2),
        ex("jump_rope", "Jump Rope", emptyList(), emptyList(), CARDIO, DURATION, rating = 3),
    )

    private val byId: Map<String, Exercise> = all.associateBy { it.id }

    fun get(id: String): Exercise? = byId[id]
}

/** Combines built-in and user-created exercises into one lookup. */
class ExerciseCatalog(custom: List<Exercise>) {
    val all: List<Exercise> = ExerciseLibrary.all + custom
    private val byId = all.associateBy { it.id }
    operator fun get(id: String): Exercise? = byId[id]

    /** Exercises that train [muscle] directly, best evidence first. */
    fun bestFor(muscle: Muscle): List<Exercise> =
        all.filter { muscle in it.primary }
            .sortedWith(compareByDescending<Exercise> { it.rating }.thenBy { it.primary.size })

    companion object {
        val Default = ExerciseCatalog(emptyList())
    }
}
