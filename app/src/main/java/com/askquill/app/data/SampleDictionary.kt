package com.askquill.app.data

data class WordEntry(
    val word: String,
    val ipa: String = "",
    val partOfSpeech: String,
    val definition: String,
    val example: String = "",
    val etymology: String = "",
    val synonyms: List<String> = emptyList(),
    val aiInsight: String = "",
    val nuanceTip: String = ""
)

object SampleDictionary {
    val wordOfTheDay = WordEntry(
        word = "Petrichor",
        ipa = "/ˈpɛt.rɪ.kɔːr/",
        partOfSpeech = "noun",
        definition = "A pleasant, earthy smell produced when rain falls on dry ground.",
        example = "“The petrichor after the storm made the whole street smell new.”",
        etymology = "Coined in 1964 from Greek petra (stone) + ichor (the fluid flowing in the veins of the gods).",
        synonyms = listOf("earthy scent", "rain smell", "geosmin"),
        aiInsight = "Used when you want to describe that fresh, unmistakable scent right as rain hits warm pavement or dry soil—much more evocative than simply saying 'rain smell'.",
        nuanceTip = "Mostly literary or descriptive; in casual speech people often say 'it smells like rain', while petrichor adds poetic precision."
    )

    val entries = listOf(
        wordOfTheDay,
        WordEntry(
            word = "Ephemeral",
            ipa = "/ɪˈfɛm.ər.əl/",
            partOfSpeech = "adjective",
            definition = "Lasting for a very short time; fleeting or transitory.",
            example = "“Cherry blossoms are prized for their ephemeral beauty each spring.”",
            etymology = "From Greek ephēmeros, meaning 'lasting only a day'.",
            synonyms = listOf("fleeting", "transient", "brief", "short-lived"),
            aiInsight = "Describes something that is brief by nature, often with a bittersweet or appreciative tone—like a sunset, a trend, or morning mist.",
            nuanceTip = "Unlike 'temporary' (which sounds practical or scheduled), 'ephemeral' feels poetic and delicate."
        ),
        WordEntry(
            word = "Serendipity",
            ipa = "/ˌsɛr.ənˈdɪp.ɪ.ti/",
            partOfSpeech = "noun",
            definition = "The occurrence of finding valuable or agreeable things by chance.",
            example = "“Meeting her future co-founder on a delayed train was pure serendipity.”",
            etymology = "Coined by Horace Walpole in 1754 from the Persian fairy tale 'The Three Princes of Serendip'.",
            synonyms = listOf("happy accident", "fortuity", "good fortune"),
            aiInsight = "Not just luck—serendipity means stumbling upon something wonderful when you weren't even looking for it.",
            nuanceTip = "Always positive. 'Coincidence' is neutral, whereas 'serendipity' implies a delightful surprise."
        ),
        WordEntry(
            word = "Mellifluous",
            ipa = "/məˈlɪf.lu.əs/",
            partOfSpeech = "adjective",
            definition = "Sweet or musical; pleasant to hear.",
            example = "“The audiobook narrator’s mellifluous voice kept everyone listening.”",
            etymology = "From Latin mel (honey) + fluere (to flow)—literally 'flowing with honey'.",
            synonyms = listOf("melodious", "smooth", "dulcet", "velvety"),
            aiInsight = "Describes a voice, music, or prose that flows effortlessly and sounds rich and soothing.",
            nuanceTip = "Stronger and more formal than 'smooth' or 'pleasant'; ideal for voices, jazz, or lyrical writing."
        ),
        WordEntry(
            word = "Pragmatic",
            ipa = "/præɡˈmæt.ɪk/",
            partOfSpeech = "adjective",
            definition = "Dealing with things sensibly and realistically based on practical considerations.",
            example = "“Instead of chasing perfection, she took a pragmatic approach to ship on time.”",
            etymology = "From Greek pragmatikos ('relating to fact'), from pragma ('deed, act').",
            synonyms = listOf("practical", "realistic", "sensible", "matter-of-fact"),
            aiInsight = "Means focusing on what actually works in the real world rather than getting stuck on theory or idealism.",
            nuanceTip = "Generally complimentary, though it can hint at compromising ideals for results."
        ),
        WordEntry(
            word = "Ubiquitous",
            ipa = "/juːˈbɪk.wɪ.təs/",
            partOfSpeech = "adjective",
            definition = "Present, appearing, or found everywhere at the same time.",
            example = "“Smartphones have become ubiquitous in modern daily life.”",
            etymology = "From Latin ubique ('everywhere').",
            synonyms = listOf("omnipresent", "everywhere", "pervasive", "universal"),
            aiInsight = "A crisp way to say something is so common that you see it wherever you look.",
            nuanceTip = "More neutral than 'pervasive' (which can sound slightly negative) and less theological than 'omnipresent'."
        ),
        WordEntry(
            word = "Lucid",
            ipa = "/ˈluː.sɪd/",
            partOfSpeech = "adjective",
            definition = "Expressed clearly and easy to understand; showing clear perception.",
            example = "“Her explanation of quantum computing was remarkably lucid.”",
            etymology = "From Latin lucidus ('light, bright, clear'), from lux ('light').",
            synonyms = listOf("clear", "coherent", "intelligible", "crystal-clear"),
            aiInsight = "Captures both clarity of thought and clarity of explanation—as if light is shining through the idea.",
            nuanceTip = "Used for writing/explanations ('a lucid argument') and states of mind ('lucid dreaming')."
        )
    )

}
