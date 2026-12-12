package com.ascend.fitness.domain

/** A study the app's rules or exercise mappings rely on. Mirrors docs/RESEARCH.md. */
data class Study(val topic: String, val finding: String, val citation: String, val url: String)

object Research {
    val principles = listOf(
        Study(
            "Counting sets",
            "Fractional counting (direct sets = 1, indirect sets = ½) predicted hypertrophy and strength best; gains rise with weekly volume but with diminishing returns.",
            "Pelland JC et al. Sports Med 2026;56(2):481-505",
            "https://doi.org/10.1007/s40279-025-02344-w",
        ),
        Study(
            "Weekly volume",
            "Graded dose-response between weekly sets and muscle growth; ≥10 sets/muscle/week outperformed <5.",
            "Schoenfeld BJ, Ogborn D, Krieger JW. J Sports Sci 2017;35(11):1073-1082",
            "https://doi.org/10.1080/02640414.2016.1210197",
        ),
        Study(
            "Frequency",
            "Training a muscle at least twice per week produced more growth than once per week at matched volume.",
            "Schoenfeld BJ, Ogborn D, Krieger JW. Sports Med 2016;46(11):1689-1697",
            "https://doi.org/10.1007/s40279-016-0543-8",
        ),
        Study(
            "Load / rep range",
            "Low- and high-load training (taken close to failure) grow muscle similarly; heavy loads are better for 1RM strength. Hence any set of ~5–30 reps counts.",
            "Schoenfeld BJ et al. J Strength Cond Res 2017;31(12):3508-3523",
            "https://doi.org/10.1519/JSC.0000000000002200",
        ),
        Study(
            "Estimated 1RM",
            "Epley-type equations estimate 1RM accurately up to ~10 reps; the app only estimates from sets of 1–12 reps.",
            "LeSuer DA et al. J Strength Cond Res 1997;11(4):211-213",
            "https://journals.lww.com/nsca-jscr/abstract/1997/11000/the_accuracy_of_prediction_equations_for.1.aspx",
        ),
    )

    val exercises = listOf(
        Study("Squat depth", "10 weeks of squats grew the vasti, adductors and gluteus maximus (more with full depth) but not the hamstrings or rectus femoris, so squats count only for quads, glutes and adductors.",
            "Kubo K et al. Eur J Appl Physiol 2019;119(9):1933-1942", "https://doi.org/10.1007/s00421-019-04181-y"),
        Study("Bench incline", "Across 0–60° benches, ~30° maximised upper pectoralis activity; steeper angles shifted work to the anterior deltoid.",
            "Rodríguez-Ridao D et al. IJERPH 2020;17(19):7339", "https://doi.org/10.3390/ijerph17197339"),
        Study("Push-up vs bench", "Bench press and push-up performed at comparable muscle activity gave similar strength gains.",
            "Calatayud J et al. J Strength Cond Res 2015;29(1):246-253", "https://pubmed.ncbi.nlm.nih.gov/24983847/"),
        Study("Pull-up vs chin-up", "Latissimus dorsi is the prime mover in both; the chin-up recruits the biceps and pectoralis more.",
            "Youdas JW et al. J Strength Cond Res 2010;24(12):3404-3414", "https://doi.org/10.1519/JSC.0b013e3181f1598c"),
        Study("Pulldown grip width", "Narrow, medium and wide pronated grips produced similar latissimus activation.",
            "Andersen V et al. J Strength Cond Res 2014;28(4):1135-1142", "https://doi.org/10.1097/JSC.0000000000000232"),
        Study("Pulldown forearm orientation", "Grip width did not change latissimus activity; a pronated grip activated it more than a supinated one.",
            "Lusk SJ et al. J Strength Cond Res 2010;24(7):1895-1900", "https://doi.org/10.1519/JSC.0b013e3181ddb0ab"),
        Study("Pulldown variants", "Seven pulldown variants (grip type, width, trunk lean) compared in trained men; latissimus activation was broadly similar.",
            "Buonsenso A et al. J Funct Morphol Kinesiol 2025;10(3):345", "https://doi.org/10.3390/jfmk10030345"),
        Study("Rows", "Inverted, bent-over and one-arm cable rows differ in trunk and hip muscle demand and in lumbar spine load.",
            "Fenwick CMJ, Brown SHM, McGill SM. J Strength Cond Res 2009;23(5):1408-1417", "https://doi.org/10.1519/JSC.0b013e3181b07334"),
        Study("Hip thrust vs squat", "The barbell hip thrust produced greater gluteus maximus and biceps femoris activity than the back squat.",
            "Contreras B et al. J Appl Biomech 2015;31(6):452-458", "https://doi.org/10.1123/jab.2014-0301"),
        Study("Deadlift variants", "Hip thrust gave the highest gluteus maximus activity; the barbell deadlift loaded the hamstrings (biceps femoris) more than the hex bar deadlift.",
            "Andersen V et al. J Strength Cond Res 2018;32(3):587-593", "https://doi.org/10.1519/JSC.0000000000001826"),
        Study("Seated vs lying leg curl", "Seated (hip-flexed, longer muscle length) leg curls produced greater hamstring hypertrophy than prone leg curls.",
            "Maeo S et al. Med Sci Sports Exerc 2021;53(4):825-837", "https://doi.org/10.1249/MSS.0000000000002523"),
        Study("Overhead triceps", "Overhead elbow extensions grew the triceps — especially the long head — substantially more than the same work with arms at the side.",
            "Maeo S et al. Eur J Sport Sci 2023;23(7):1240-1250", "https://doi.org/10.1080/17461391.2022.2100279"),
        Study("Calf raises", "Standing (straight-knee) calf raises grew the gastrocnemius more than seated raises.",
            "Kinoshita M et al. Front Physiol 2023;14:1272106", "https://doi.org/10.3389/fphys.2023.1272106"),
        Study("Lateral & front raises", "Lateral-raise variants strongly target the medial deltoid; the front raise shifts work to the anterior deltoid.",
            "Coratella G et al. IJERPH 2020;17(17):6015", "https://doi.org/10.3390/ijerph17176015"),
        Study("Shoulder press", "Seated vs standing and barbell vs dumbbell presses change deltoid activity and 1RM.",
            "Saeterbakken AH, Fimland MS. J Strength Cond Res 2013;27(7):1824-1831", "https://doi.org/10.1519/JSC.0b013e318276b873"),
        Study("Curl grip", "A supinated grip maximised biceps brachii excitation; pronated/neutral grips shifted work to the brachioradialis (forearm).",
            "Coratella G et al. Sports 2023;11(3):64", "https://doi.org/10.3390/sports11030064"),
        Study("Curl variants", "Dumbbell, straight-bar and EZ-bar curls all train the biceps and brachioradialis with modest differences between variants.",
            "Marcolin G et al. PeerJ 2018;6:e5165", "https://doi.org/10.7717/peerj.5165"),
        Study("Abdominal exercises", "Ab-wheel rollouts, hanging knee raises and reverse crunches were among the most effective at activating the abdominals and obliques.",
            "Escamilla RF et al. Phys Ther 2006;86(5):656-671", "https://pubmed.ncbi.nlm.nih.gov/16649890/"),
        Study("Squat knee mechanics", "Review of squat biomechanics: the quadriceps dominate knee extension, with lower hamstring and gastrocnemius co-activation.",
            "Escamilla RF. Med Sci Sports Exerc 2001;33(1):127-141", "https://doi.org/10.1097/00005768-200101000-00020"),
    )
}
