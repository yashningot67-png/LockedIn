package com.lockedin

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class ZMsg(val me: Boolean, val text: String, val ts: Long = System.currentTimeMillis())

// ZARVIS = the AI companion of Locked In. All ZARVIS logic lives here; the name is defined ONLY in NAME.
object Zarvis {
    const val NAME = "ZARVIS"
    var lastAiError: String = ""

    private fun p(c: Context) = Store.p(c)
    fun on(c: Context, k: String, def: Boolean) = p(c).getBoolean("zv_$k", def)
    fun setOn(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean("zv_$k", v).apply()
    fun num(c: Context, k: String, def: Int) = p(c).getInt("zv_$k", def)
    fun setNum(c: Context, k: String, v: Int) = p(c).edit().putInt("zv_$k", v).apply()

    private fun pick(c: Context, en: String, hg: String, hi: String) = when (L.lang(c)) { 0 -> en; 2 -> hi; else -> hg }
    private fun nm(c: Context) = Store.name(c)
    private fun tone(c: Context) = L.inten(c).coerceIn(0, 2)
    private fun tpick(c: Context, a: String, b: String, d: String) = when (tone(c)) { 0 -> a; 2 -> d; else -> b }

    // ---------- quiet hours / casual limits ----------
    fun quiet(c: Context): Boolean {
        if (!on(c, "quiet", true)) return false
        val s = num(c, "qs", 23); val e = num(c, "qe", 6)
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (s == e) return false
        return if (s > e) (h >= s || h < e) else (h in s until e)
    }
    fun casualOk(c: Context): Boolean {
        if (!on(c, "cas", true) || quiet(c)) return false
        return p(c).getInt("zv_cc_" + Store.day(), 0) < num(c, "max", 3)
    }
    fun casualSent(c: Context) { val k = "zv_cc_" + Store.day(); p(c).edit().putInt(k, p(c).getInt(k, 0) + 1).apply() }

    // ---------- goal awareness ----------
    fun goalNudge(c: Context): String = when (L.cat(c)) {
        "career" -> pick(c, "Every focused session builds your career.", "Har focused session aapke career ko aage badhata hai.", "हर फोकस्ड सेशन आपके करियर को आगे बढ़ाता है।")
        "fit" -> pick(c, "Every rep and every meal moves your body goal forward.", "Har rep aur har meal aapke fitness goal ko aage badhata hai.", "हर रेप और हर मील आपके फिटनेस लक्ष्य को आगे बढ़ाता है।")
        "money" -> pick(c, "Every disciplined day builds your business.", "Har disciplined din aapke business ko majboot banata hai.", "हर अनुशासित दिन आपके बिज़नेस को मज़बूत बनाता है।")
        else -> pick(c, "Small steps, every day, toward your goal.", "Roz chhote kadam, aapke goal ki taraf.", "रोज़ छोटे कदम, आपके लक्ष्य की ओर।")
    }

    // ---------- notification texts (ZARVIS voice) ----------
    fun preTxt(c: Context, t: String): String { val n = nm(c)
        return pick(c, "Your next mission is approaching, $n. $t starts in 5 minutes. Get your setup ready. ${goalNudge(c)}",
            "$n, aapka agla mission aane wala hai. $t 5 minute mein shuru hoga. Setup ready kar lijiye. ${goalNudge(c)}",
            "$n, आपका अगला मिशन आने वाला है। $t 5 मिनट में शुरू होगा। तैयारी कर लीजिए। ${goalNudge(c)}") }
    fun startTxt(c: Context, t: String): String { val n = nm(c)
        return pick(c, "It's time, $n. $t starts now. Let's get this done.", "Samay ho gaya, $n. $t abhi shuru hota hai. Chaliye isse poora karte hain.", "समय हो गया, $n. $t अभी शुरू होता है। चलिए इसे पूरा करते हैं।") }
    fun remTxt(c: Context, t: String, x: String): String { val n = nm(c)
        return pick(c, "$x left on $t. Keep going, $n. Finish strong.", "$t mein $x baaki hain. Lage rahiye, $n. Strong finish kijiye.", "$t में $x बाकी हैं। लगे रहिए, $n. मज़बूती से खत्म कीजिए।") }
    fun missTxt(c: Context, t: String): String { val n = nm(c)
        return when (L.lang(c)) {
            0 -> tpick(c, "$t hasn't been started yet. Was something holding you back? Open ZARVIS and we'll figure it out together.",
                "$t is still not started. What got in the way? Tell me and let's fix it.",
                "$t is still sitting there untouched, $n. No excuses. Start it now or tell me what is really stopping you.")
            2 -> tpick(c, "$t अभी शुरू नहीं हुआ है। क्या कुछ रोक रहा था? ZARVIS खोलिए, साथ मिलकर समझते हैं।",
                "$t अभी भी शुरू नहीं हुआ। क्या बाधा आई? बताइए, हम इसे ठीक करेंगे।",
                "$t अभी भी वैसे ही पड़ा है, $n. कोई बहाना नहीं। अभी शुरू कीजिए या बताइए असली रुकावट क्या है।")
            else -> tpick(c, "$t abhi tak shuru nahi hua. Kya kuch rok raha tha? ZARVIS kholiye, saath mein samajhte hain.",
                "$t abhi bhi shuru nahi hua. Kya rukawat aayi? Bataiye, hum ise theek karenge.",
                "$t abhi bhi waise hi pada hai, $n. Koi bahana nahi. Abhi shuru kijiye ya bataiye asli rukawat kya hai.")
        } }
    fun eveTxt(c: Context, undone: Int): String { val n = nm(c)
        return if (undone > 0) pick(c, "Evening check-in, $n. $undone strict task(s) still open. Close them before the audit.",
            "Evening check-in, $n. $undone strict task abhi baaki hain. Audit se pehle inhe khatam kijiye.",
            "शाम का चेक-इन, $n. $undone स्ट्रिक्ट टास्क अभी बाकी हैं। ऑडिट से पहले इन्हें पूरा कीजिए।")
        else pick(c, "All strict tasks are done today. Strong work, $n. See you at the audit.", "Aaj ke saare strict task ho gaye. Bahut badhiya, $n. Audit pe milte hain.", "आज के सारे स्ट्रिक्ट टास्क पूरे हो गए। बहुत बढ़िया, $n. ऑडिट पर मिलते हैं।") }
    fun auditTxt(c: Context): String { val n = nm(c)
        return pick(c, "Good evening, $n! It's time for our daily review. Let's see how today went.", "Good evening, $n! Daily review ka samay ho gaya. Dekhte hain aaj ka din kaisa gaya.", "शुभ संध्या, $n! डेली रिव्यू का समय हो गया। देखते हैं आज का दिन कैसा रहा।") }
    fun riskTxt(c: Context): String { val n = nm(c)
        return pick(c, "Your streak is at risk, $n. The audit is still pending. Let's close it now.", "$n, aapka streak khatre mein hai. Audit abhi baaki hai. Ise abhi poora kar lete hain.", "$n, आपका स्ट्रीक खतरे में है। ऑडिट अभी बाकी है। इसे अभी पूरा कर लेते हैं।") }

    fun casualTitle(c: Context): String { val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return NAME + " · " + (if (h in 5..11) pick(c, "Good morning", "Good morning", "सुप्रभात") else if (h in 12..16) pick(c, "Quick reminder", "Quick reminder", "छोटा रिमाइंडर") else pick(c, "Daily check-in", "Daily check-in", "डेली चेक-इन")) }
    fun casualTxt(c: Context): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); val seed = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + h
        val slot = if (h in 5..11) 0 else if (h in 12..16) 1 else 2
        p(c).getString("zv_cn_" + Store.day() + "_" + slot, null)?.let { if (it.isNotBlank()) return it }
        val en = arrayOf(arrayOf("A new day, another chance to get closer to your goal.", "Start with the one task that matters most today."),
            arrayOf("Your future depends on the small decisions you make today.", "Don't let a temporary distraction beat your long-term mission."),
            arrayOf("Have you made progress on what matters most today?", "Finish the day on your terms, not your phone's."))
        val hg = arrayOf(arrayOf("Naya din, goal ke kareeb jaane ka ek aur mauka.", "Aaj sabse zaroori task se shuruaat kijiye."),
            arrayOf("Aapka future aaj ke chhote faislon par tika hai.", "Ek chhoti distraction ko apne bade mission se jeetne mat dijiye."),
            arrayOf("Kya aaj aapne sabse zaroori kaam mein progress ki?", "Din ko apne tareeke se khatam kijiye, phone ke tareeke se nahi."))
        val hi = arrayOf(arrayOf("नया दिन, लक्ष्य के और करीब जाने का एक और मौका।", "आज सबसे ज़रूरी टास्क से शुरुआत कीजिए।"),
            arrayOf("आपका भविष्य आज के छोटे फैसलों पर टिका है।", "एक छोटी डिस्ट्रैक्शन को अपने बड़े मिशन से जीतने मत दीजिए।"),
            arrayOf("क्या आज आपने सबसे ज़रूरी काम में प्रगति की?", "दिन को अपने तरीके से खत्म कीजिए, फोन के तरीके से नहीं।"))
        val pool = when (L.lang(c)) { 0 -> en; 2 -> hi; else -> hg }
        return pool[slot][seed % 2] + " " + goalNudge(c)
    }

    // ---------- today data ----------
    private fun st(c: Context, t: Task): Int { val e = Store.log(c).optJSONObject(t.id); return if (e == null) 0 else if (e.has("e")) 2 else if (e.has("x")) 3 else if (e.has("s")) 1 else 0 }
    private fun stName(c: Context, s: Int) = when (s) { 2 -> pick(c, "done", "ho gaya", "पूरा"); 1 -> pick(c, "running", "chal raha", "चालू"); 3 -> pick(c, "skipped", "skip", "छोड़ा"); else -> pick(c, "pending", "baaki", "बाकी") }

    fun homeLine(c: Context): String {
        val now = Store.nowMin(); val l = Store.log(c)
        val next = Store.todays(c).filter { it.strict && it.mins >= now && l.optJSONObject(it.id) == null }.minByOrNull { it.mins }
        val und = Store.undone(c)
        return if (next != null) pick(c, "Next mission: ${next.title} at ${next.time}.", "Agla mission: ${next.title}, ${next.time} baje.", "अगला मिशन: ${next.title}, ${next.time} बजे।")
        else if (und > 0) pick(c, "$und strict task(s) still open today.", "Aaj $und strict task abhi baaki hain.", "आज $und स्ट्रिक्ट टास्क अभी बाकी हैं।")
        else pick(c, "You're on track. Ask me anything about your goal.", "Aap track pe hain. Apne goal ke baare mein kuch bhi poochiye.", "आप सही रास्ते पर हैं। अपने लक्ष्य के बारे में कुछ भी पूछिए।")
    }

    private fun weekAvg(c: Context): Int { var s = 0; var n = 0; for (i in 0..6) { val v = Store.pctAt(c, i); if (v >= 0) { s += v; n++ } }; return if (n == 0) -1 else s / n }

    // ---------- goal playbooks (concrete steps the small model can use) ----------
    fun playbookSteps(c: Context): List<String> {
        val g = Store.goal(c).lowercase()
        return when {
            has(g, "cyber", "security", "hack", "pentest", "infosec", "साइबर") -> listOf(
                "Linux basics (commands, permissions, bash)", "Networking (TCP/IP, DNS, HTTP, ports)", "Python scripting for automation",
                "DSA basics (arrays, strings, hash maps), 1-2 problems a day", "Web security (OWASP Top 10) on TryHackMe or PortSwigger labs",
                "Small projects: port scanner, log analyzer, home lab", "Write short notes of every lab you finish", "CompTIA Security+ or eJPT later")
            has(g, "dsa", "coding", "programming", "developer", "software", "python", "java", "placement", "code") -> listOf(
                "Pick one language and finish its basics", "Arrays and strings problems daily", "Hash maps, stacks, queues", "Recursion and trees",
                "Build one small project every 2 weeks", "Use Git and put projects on GitHub", "Revise mistakes every Sunday")
            has(g, "gym", "fitness", "muscle", "weight", "bulk", "body", "workout", "fit") -> listOf(
                "Train 4 days a week (upper/lower or push/pull/legs)", "Progressive overload: add a little weight or reps each week", "Protein in every meal",
                "Sleep 7-8 hours", "Track body weight once a week", "Keep form clean before going heavy")
            has(g, "business", "startup", "money", "income", "earn", "freelanc", "invest") -> listOf(
                "Pick one clear problem to solve", "Talk to 5 possible customers", "Build the smallest working version", "Get the first paying customer",
                "Track income and expenses weekly", "Review what worked every Sunday")
            else -> listOf("Define the goal as one clear sentence", "Split it into weekly milestones", "Pick 2-3 daily tasks that serve it", "Do the hardest task first", "Review progress every Sunday")
        }
    }

    // ---------- context for the AI ----------
    private fun example(c: Context): String {
        val st = playbookSteps(c); val s0 = st[0]; val s1 = st.getOrElse(1) { st[0] }
        return when (L.lang(c)) {
            0 -> "EXAMPLE\nUser: What should I do today for my goal?\n$NAME: Start with $s0 for 45 minutes, then spend 30 minutes on $s1. Finish by writing 3 lines about what you learned. Which of your tasks today is the most important one?"
            2 -> "EXAMPLE\nUser: आज मुझे अपने लक्ष्य के लिए क्या करना चाहिए?\n$NAME: आज $s0 पर 45 मिनट लगाइए, फिर $s1 पर 30 मिनट। अंत में 3 लाइन में लिखिए कि क्या सीखा। आज आपका सबसे ज़रूरी टास्क कौन सा है?"
            else -> "EXAMPLE\nUser: Aaj mujhe apne goal ke liye kya karna chahiye?\n$NAME: Aaj $s0 par 45 minute lagaiye, phir $s1 par 30 minute. Ant mein 3 line mein likhiye ki kya seekha. Aaj aapka sabse zaroori task kaunsa hai?"
        }
    }

    fun systemPrompt(c: Context): String {
        val n = nm(c)
        val lang = when (L.lang(c)) {
            0 -> "Always reply in English."
            2 -> "Always reply in Hindi written in Devanagari script, never in English sentences."
            else -> "Always reply in Hinglish: Hindi written in Roman letters mixed with simple English words. Always use the respectful 'aap' form. Never reply in pure English."
        }
        val tn = when (tone(c)) { 0 -> "Tone: warm, patient and encouraging."; 2 -> "Tone: tough no-nonsense coach, firm but never abusive."; else -> "Tone: direct, clear and honest, like a serious coach." }
        val tasks = Store.todays(c).sortedBy { it.mins }.joinToString("; ") { it.title + " " + it.time + " (" + stName(c, st(c, it)) + ")" }.ifBlank { "none" }
        val (dn, tt) = Store.liveProgress(c)
        val wk = weekAvg(c)
        var aud = ""
        try { for (d in listOf(Store.day(), Store.key(1))) { val s = p(c).getString("ad_$d", null); if (s != null) { aud = "last audit score " + JSONObject(s).optInt("sc", -1); break } } } catch (e: Exception) {}
        val steps = playbookSteps(c).joinToString("; ")
        return "You are $NAME, a goal-focused personal coach inside the Locked In app. Talk like a smart, caring human coach, not like a quote generator.\n" +
            "RULES: 1) Answer the user's actual question first with concrete next steps. 2) For goal, study or planning questions use the PLAYBOOK below and name specific topics and minutes. " +
            "3) Never reply with only motivation. 4) Maximum 5 short sentences, then ONE short follow-up question. 5) $lang 6) $tn " +
            "7) No medical, legal or financial advice. Never insult or shame the user. 8) You cannot change tasks; tell the user to do it in the app.\n" +
            "USER: $n. GOAL: ${Store.goalShort(c)}\nPLAYBOOK for this goal: $steps\n" +
            "TODAY: strict tasks done $dn of $tt; tasks: $tasks. Streak ${Store.streak(c)} days (best ${Store.best(c)}); rank ${Store.rankName(c)}, ${Store.xp(c)} XP; 7-day average " +
            (if (wk >= 0) "$wk%" else "unknown") + (if (aud.isNotEmpty()) "; $aud" else "") + "." + (lastAssessment(c)?.let { " Last audit: ${it.take(220)}" } ?: "") + "\n" + example(c)
    }

    // ---------- basic (template) brain ----------
    private fun has(s: String, vararg k: String) = k.any { s.contains(it) }

    fun templateReply(c: Context, text: String): String {
        val s = text.lowercase(); val n = nm(c)
        val ls = L.lang(c)
        if (has(s, "plan", "schedule", "aaj ka", "din plan", "प्लान", "आज का")) {
            val ts = Store.todays(c).sortedBy { it.mins }
            if (ts.isEmpty()) return pick(c, "No tasks are set for today yet. Add 2-3 strict tasks that serve your goal: ${Store.goalShort(c)}",
                "Aaj ke liye abhi koi task nahi hai. Apne goal ke liye 2-3 strict task add kijiye: ${Store.goalShort(c)}",
                "आज के लिए अभी कोई टास्क नहीं है। अपने लक्ष्य के लिए 2-3 स्ट्रिक्ट टास्क जोड़िए: ${Store.goalShort(c)}")
            val lst = ts.take(6).joinToString("\n") { "• " + it.time + "  " + it.title + " (" + stName(c, st(c, it)) + ")" }
            return pick(c, "Here is your day, $n:\n$lst\nDo the most important task first, before any distracting app.",
                "Ye raha aapka din, $n:\n$lst\nSabse zaroori task pehle kijiye, kisi bhi distracting app se pehle.",
                "ये रहा आपका दिन, $n:\n$lst\nसबसे ज़रूरी टास्क पहले कीजिए, किसी भी डिस्ट्रैक्टिंग ऐप से पहले।")
        }
        if (has(s, "progress", "track", "kitna", "complete", "प्रगति", "कितना")) {
            val (dn, tt) = Store.liveProgress(c); val wk = weekAvg(c)
            val w = if (wk >= 0) pick(c, " Your 7-day average is $wk%.", " Aapka 7 din ka average $wk% hai.", " आपका 7 दिन का औसत $wk% है।") else ""
            return pick(c, "Today: $dn of $tt strict tasks done. Streak: ${Store.streak(c)} days.$w ${goalNudge(c)}",
                "Aaj: $tt mein se $dn strict task poore. Streak: ${Store.streak(c)} din.$w ${goalNudge(c)}",
                "आज: $tt में से $dn स्ट्रिक्ट टास्क पूरे। स्ट्रीक: ${Store.streak(c)} दिन।$w ${goalNudge(c)}")
        }
        if (has(s, "stat", "rank", "xp", "streak", "score", "स्टैट", "रैंक")) {
            val wk = weekAvg(c)
            return pick(c, "Rank ${Store.rankName(c)} with ${Store.xp(c)} XP. Streak ${Store.streak(c)} days (best ${Store.best(c)})." + (if (wk >= 0) " 7-day average: $wk%." else ""),
                "Rank ${Store.rankName(c)}, ${Store.xp(c)} XP. Streak ${Store.streak(c)} din (best ${Store.best(c)})." + (if (wk >= 0) " 7 din ka average: $wk%." else ""),
                "रैंक ${Store.rankName(c)}, ${Store.xp(c)} XP। स्ट्रीक ${Store.streak(c)} दिन (बेस्ट ${Store.best(c)})।" + (if (wk >= 0) " 7 दिन का औसत: $wk%।" else ""))
        }
        if (has(s, "scroll", "instagram", "reel", "youtube", "phone", "distract", "game", "फोन", "रील"))
            return pick(c, "Thanks for being honest. Distractions hurt today. Tomorrow, finish your most important task before opening any distracting app.",
                "Honest hone ke liye shukriya. Aaj distraction ne nuksan kiya. Kal sabse zaroori task pehle khatam kijiye, phir koi distracting app kholiye.",
                "ईमानदार होने के लिए धन्यवाद। आज डिस्ट्रैक्शन ने नुकसान किया। कल सबसे ज़रूरी टास्क पहले पूरा कीजिए, फिर कोई डिस्ट्रैक्टिंग ऐप खोलिए।")
        if (has(s, "tired", "thak", "sleep", "neend", "नींद", "थक"))
            return pick(c, "Tiredness is real. Do a 10-minute version of the task first; starting is the hard part. And protect tonight's sleep.",
                "Thakaan asli hoti hai. Task ka 10 minute wala chhota version pehle kijiye; shuru karna hi sabse mushkil hai. Aur aaj raat ki neend bachaiye.",
                "थकान असली होती है। टास्क का 10 मिनट वाला छोटा रूप पहले कीजिए; शुरू करना ही सबसे मुश्किल है। और आज रात की नींद बचाइए।")
        if (has(s, "busy", "college", "class", "exam", "time nahi", "व्यस्त", "कॉलेज"))
            return pick(c, "A busy day happens. Tell me your free slots and we'll fit the one task that matters most.",
                "Busy din hote hain. Apne free slots bataiye, hum sabse zaroori ek task ko usme fit karte hain.",
                "व्यस्त दिन होते हैं। अपने खाली स्लॉट बताइए, हम सबसे ज़रूरी एक टास्क उसमें फिट करते हैं।")
        if (has(s, "motiv", "himmat", "lazy", "bore", "mood", "मोटिव", "प्रेरणा", "आलस")) return L.dose(c) + "\n" + goalNudge(c)
        if (has(s, "learn", "seekh", "sikh", "study", "padh", "roadmap", "skill", "kya karun", "what should i", "सीख", "पढ़", "रोडमैप")) {
            val st = playbookSteps(c).take(5).mapIndexed { i, x -> "${i + 1}. $x" }.joinToString("\n")
            return pick(c, "For your goal, in this order:\n$st\nStart with step 1 today for 45 minutes.", "Aapke goal ke liye is order mein chaliye:\n$st\nAaj step 1 se 45 minute shuru kijiye.", "आपके लक्ष्य के लिए इस क्रम में चलिए:\n$st\nआज स्टेप 1 से 45 मिनट शुरू कीजिए।")
        }
        if (has(s, "audit", "review", "ऑडिट")) return lastAssessment(c) ?: auditTxt(c)
        if (has(s, "goal", "lakshya", "target", "लक्ष्य")) return pick(c, "Your mission: ${Store.goalShort(c)} Everything I suggest is built around it.", "Aapka mission: ${Store.goalShort(c)} Main jo bhi suggest karta hoon, usi ke hisaab se hota hai.", "आपका मिशन: ${Store.goalShort(c)} मैं जो भी सुझाता हूँ, उसी के हिसाब से होता है।")
        if (has(s, "hi", "hello", "hey", "namaste", "नमस्ते")) return L.greet(c) + " " + homeLine(c)
        val basic = if (ZarvisLocalAI.supported()) pick(c, " Load an AI model in ZARVIS settings for open conversation.", " Open conversation ke liye ZARVIS settings mein AI model load kijiye.", " खुली बातचीत के लिए ZARVIS सेटिंग्स में AI मॉडल लोड कीजिए।") else ""
        return pick(c, "I'm in basic mode: I can plan your day, track progress, show stats and keep you motivated.$basic",
            "Main basic mode mein hoon: din plan karna, progress track karna, stats dikhana aur motivate karna kar sakta hoon.$basic",
            "मैं बेसिक मोड में हूँ: दिन प्लान करना, प्रगति ट्रैक करना, स्टैट्स दिखाना और प्रेरित रखना कर सकता हूँ।$basic")
    }

    // ---------- chat history ----------
    fun load(c: Context): MutableList<ZMsg> {
        val out = ArrayList<ZMsg>()
        try { val a = JSONArray(p(c).getString("zv_chat", "[]")); for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(ZMsg(o.getInt("m") == 1, o.getString("t"), o.optLong("s", 0L))) } } catch (e: Exception) {}
        return out
    }
    fun save(c: Context, l: List<ZMsg>) {
        if (!on(c, "mem", true)) return
        val a = JSONArray(); l.takeLast(50).forEach { a.put(JSONObject().put("m", if (it.me) 1 else 0).put("t", it.text).put("s", it.ts)) }
        p(c).edit().putString("zv_chat", a.toString()).apply()
    }
    fun clear(c: Context) { p(c).edit().remove("zv_chat").apply() }

    // ---------- brain: local AI first, template fallback ----------
    fun reply(c: Context, hist: List<ZMsg>, user: String, onChunk: (String) -> Unit, onDone: () -> Unit) {
        val fallback = { onChunk(templateReply(c, user)); onDone() }
        if (!ZarvisLocalAI.supported() || !ZarvisLocalAI.hasModel(c)) { fallback(); return }
        var got = false
        ZarvisLocalAI.ask(c, systemPrompt(c), hist.map { Pair(it.me, it.text) }, user,
            { ch -> got = true; onChunk(ch) },
            { onDone() },
            { err -> lastAiError = err; if (!got) fallback() else onDone() })
    }

    // ---------- audit helpers ----------
    fun auditOpen(c: Context) = auditTxt(c)
    fun adaptiveQ(c: Context, missed: List<String>): String {
        if (missed.isEmpty()) return pick(c, "Everything was completed today. What helped you most?", "Aaj sab kuch poora hua. Aapko sabse zyada kis cheez ne madad ki?", "आज सब कुछ पूरा हुआ। आपको सबसे ज़्यादा किस चीज़ ने मदद की?")
        val t = missed.first()
        return pick(c, "${missed.size} task(s) were not completed, starting with $t. What was the real reason?", "${missed.size} task poore nahi hue, jaise $t. Asli wajah kya thi?", "${missed.size} टास्क पूरे नहीं हुए, जैसे $t। असली वजह क्या थी?")
    }
    fun assessment(c: Context, o: Store.AuditOut): String {
        val sc = o.score; val idx = intArrayOf(0, 2, 3); val v = intArrayOf(sc.comp, sc.disc, sc.cons)
        val weak = v.indices.minByOrNull { v[it] } ?: 0; val strong = v.indices.maxByOrNull { v[it] } ?: 0
        val tip = when (idx[weak]) {
            0 -> pick(c, "Tomorrow, start your most important task before opening any distracting app.", "Kal sabse zaroori task pehle kijiye, phir koi distracting app kholiye.", "कल सबसे ज़रूरी टास्क पहले कीजिए, फिर कोई डिस्ट्रैक्टिंग ऐप खोलिए।")
            2 -> pick(c, "Tomorrow, be at your task at the planned minute.", "Kal planned minute par hi task shuru kijiye.", "कल प्लान किए गए मिनट पर ही टास्क शुरू कीजिए।")
            else -> pick(c, "Protect your streak: do the first task early tomorrow.", "Streak bachaiye: kal pehla task jaldi kijiye.", "स्ट्रीक बचाइए: कल पहला टास्क जल्दी कीजिए।")
        }
        return pick(c, "Final assessment: ${sc.total}/100 (${L.t(c, "lv" + o.level)}). Strongest: ${L.t(c, "c" + idx[strong])}. Weakest: ${L.t(c, "c" + idx[weak])}. $tip",
            "Final assessment: ${sc.total}/100 (${L.t(c, "lv" + o.level)}). Sabse strong: ${L.t(c, "c" + idx[strong])}. Sabse kamzor: ${L.t(c, "c" + idx[weak])}. $tip",
            "फाइनल असेसमेंट: ${sc.total}/100 (${L.t(c, "lv" + o.level)}). सबसे मज़बूत: ${L.t(c, "c" + idx[strong])}. सबसे कमज़ोर: ${L.t(c, "c" + idx[weak])}. $tip")
    }
    fun lastAssessment(c: Context): String? {
        try { val a = JSONArray(p(c).getString("zv_ah", "[]")); if (a.length() > 0) return a.getJSONObject(a.length() - 1).optString("txt", "").ifBlank { null } } catch (e: Exception) {}
        return null
    }
    fun saveAudit(c: Context, day: String, o: Store.AuditOut, txt: String = "") {
        try {
            val a = JSONArray(p(c).getString("zv_ah", "[]"))
            a.put(JSONObject().put("d", day).put("sc", o.score.total).put("lv", o.level).put("txt", if (txt.isBlank()) assessment(c, o) else txt.take(900)))
            val keep = JSONArray(); val st = maxOf(0, a.length() - 60); for (i in st until a.length()) keep.put(a.get(i))
            p(c).edit().putString("zv_ah", keep.toString()).apply()
        } catch (e: Exception) {}
    }

    // ---------- intro text ----------
    fun introLine(c: Context) = pick(c, "Your personal AI companion inside Locked In.", "Locked In ke andar aapka personal AI companion.", "Locked In के अंदर आपका पर्सनल AI साथी।")
    fun introQuote(c: Context) = pick(c,
        "I'll understand your goals, track your progress, remind you of your commitments and help you stay on course. Your goals become my mission. Let's get to work.",
        "Main aapke goals samjhunga, progress track karunga, aapke commitments yaad dilaunga aur aapko sahi raste par rakhunga. Aapke goals meri mission hain. Chaliye kaam shuru karein.",
        "मैं आपके लक्ष्य समझूँगा, प्रगति ट्रैक करूँगा, आपकी प्रतिबद्धताएँ याद दिलाऊँगा और आपको सही रास्ते पर रखूँगा। आपके लक्ष्य मेरा मिशन हैं। चलिए काम शुरू करें।")

    // ---------- AI-driven audit conversation ----------
    class AuditItem(val title: String, val st: Int) { var r = 7; var av = 1; var note = "" }

    fun classifyReason(t: String): Int { val x = t.lowercase()
        return when {
            has(x, "insta", "reel", "youtube", "social", "phone", "scroll", "whatsapp", "फोन", "रील") -> 1
            has(x, "game", "gaming", "pubg", "bgmi", "movie", "series", "netflix", "गेम") -> 2
            has(x, "sick", "bimar", "emergency", "guest", "family", "achanak", "unexpected", "अचानक", "बीमार") -> 5
            has(x, "too much", "unrealistic", "bahut zyada", "zyada tha", "impossible") -> 6
            has(x, "mood", "motivat", "mann nahi", "man nahi", "bore", "lazy", "aalas", "आलस", "मन नहीं") -> 4
            has(x, "time", "busy", "college", "class", "late", "samay", "व्यस्त", "समय") -> 3
            has(x, "postpone", "later", "kal ", "taal", "टाल") -> 0
            else -> 7
        } }
    fun inferAvoid(r: Int) = when (r) { 0, 1, 2, 3, 4 -> 0; 5 -> 2; else -> 1 }

    private fun stw(c: Context, it: AuditItem) = if (it.st == 1) pick(c, "partially done", "adhoora reh gaya", "अधूरा रह गया") else pick(c, "missed", "chhoot gaya", "छूट गया")

    fun auditNote(c: Context, items: List<AuditItem>, total: Int, answered: AuditItem?, next: AuditItem?): String {
        val part = items.count { it.st == 1 }; val miss = items.count { it.st == 0 }; val done = total - items.size
        val en = { x: AuditItem -> x.title + " (" + (if (x.st == 1) "partial" else "missed") + ")" }
        if (answered == null) {
            val head = "Begin the daily audit. Result: $done of $total strict tasks completed, $part partial, $miss missed."
            return if (next == null) "$head All tasks are complete. Greet the user by name, congratulate briefly, then give the final assessment: one strength and one concrete tip for tomorrow tied to the goal. Maximum 4 sentences. No question."
            else "$head Not completed: " + items.joinToString("; ", transform = en) + ". Greet the user by name in one line, state the result simply, then ask naturally why '${next.title}' was ${if (next.st == 1) "only partially done" else "missed"}. Ask only that one question."
        }
        val why = L.t(c, "r" + answered.r) + (if (answered.note.isNotBlank()) " - user said: " + answered.note else "")
        val base = "The user explained '${answered.title}': $why. React in one or two sentences: acknowledge honestly and give one practical fix."
        return if (next != null) "$base Then ask naturally why '${next.title}' was ${if (next.st == 1) "only partially done" else "missed"}. Ask only that one question."
        else "$base Then give the final assessment of the day: completion $done of $total, the main pattern in the reasons, and one concrete plan for tomorrow tied to the goal. Maximum 5 sentences in total. Do not ask a question."
    }

    fun auditFallback(c: Context, items: List<AuditItem>, total: Int, answered: AuditItem?, next: AuditItem?): String {
        val part = items.count { it.st == 1 }; val miss = items.count { it.st == 0 }; val done = total - items.size
        val sum = pick(c, "Today: $done of $total tasks done, $part partial, $miss missed.", "Aaj: $total mein se $done task poore, $part adhoore, $miss chhoote.", "आज: $total में से $done पूरे, $part अधूरे, $miss छूटे।")
        fun q(x: AuditItem) = pick(c, "Why was \"${x.title}\" ${if (x.st == 1) "only partly done" else "missed"}?", "\"${x.title}\" ${stw(c, x)} kyun?", "\"${x.title}\" ${stw(c, x)} क्यों?")
        if (answered == null) return if (next == null) auditTxt(c) + " " + sum + " " + L.t(c, "f_t" + tone(c)) else auditTxt(c) + " " + sum + "\n" + q(next)
        val ack = L.t(c, "f_p" + tone(c)) + " " + L.t(c, "f_r" + answered.r)
        if (next != null) return ack + "\n" + q(next)
        val top = items.groupBy { it.r }.maxByOrNull { it.value.size }?.key ?: 7
        return sum + " " + ack + " " + L.t(c, "f_r$top") + " " + L.t(c, "f_t" + tone(c))
    }

    fun auditSay(c: Context, hist: List<ZMsg>, note: String, onChunk: (String) -> Unit, onDone: () -> Unit, fallback: () -> String) {
        val fb = { onChunk(fallback()); onDone() }
        if (!ZarvisLocalAI.supported() || !ZarvisLocalAI.hasModel(c)) { fb(); return }
        var got = false
        val sys = systemPrompt(c) + "\nAUDIT MODE: you are running the user's end-of-day audit as a short, natural conversation, not an interrogation. Only discuss task completion. Use only the facts in the NOTE; never invent numbers or tasks."
        ZarvisLocalAI.ask(c, sys, hist.map { Pair(it.me, it.text) }, "[NOTE] $note",
            { ch -> got = true; onChunk(ch) }, { onDone() }, { err -> lastAiError = err; if (!got) fb() else onDone() })
    }

    // ---------- AI-written casual notifications (prepared in advance, shown from storage) ----------
    @Volatile private var refreshing = false
    fun refreshCasual(ctx: Context) {
        val c = ctx.applicationContext
        if (refreshing || !ZarvisLocalAI.supported() || !ZarvisLocalAI.hasModel(c) || !on(c, "cas", true)) return
        val d = Store.day()
        val todo = (0..2).filter { p(c).getString("zv_cn_${d}_$it", null) == null }
        if (todo.isEmpty()) return
        refreshing = true
        fun step(i: Int) {
            if (i >= todo.size) { refreshing = false; return }
            val slot = todo[i]; val sb = StringBuilder()
            val whenTxt = listOf("morning", "afternoon", "evening")[slot]
            val sys = systemPrompt(c) + "\nNOTIFICATION MODE: write one short push notification text for the user."
            ZarvisLocalAI.ask(c, sys, emptyList(), "[NOTE] Write ONE $whenTxt notification of at most 20 words tied to the user's goal. Plain text only: no quotes, no emojis, no question about data you do not have.",
                { sb.append(it) },
                { val t = sb.toString().trim().replace("\"", "").take(160); if (t.length > 12) p(c).edit().putString("zv_cn_${d}_$slot", t).apply(); step(i + 1) },
                { refreshing = false })
        }
        step(0)
    }
}
