package com.my.smokefree

import android.content.Context
import java.time.LocalDate

/** 설정과 기록 저장 (휴대폰 안에만) */
class Store(context: Context) {
    private val p = context.getSharedPreferences("smokefree", Context.MODE_PRIVATE)

    /** 처음 설정을 마쳤는지 */
    val ready: Boolean get() = p.contains("startAt")

    var plan: Plan
        get() = Plan(
            mode = if (p.getString("mode", null) == Mode.REDUCE.name) Mode.REDUCE else Mode.QUIT,
            startAt = p.getLong("startAt", System.currentTimeMillis()),
            quitDay = p.getLong("quitDay", LocalDate.now().toEpochDay() + 28),
            perDay = p.getInt("perDay", 10),
            packPrice = p.getInt("packPrice", 4500),
            perPack = p.getInt("perPack", 20),
            smokedMonths = p.getInt("smokedMonths", 0),
        )
        set(v) {
            p.edit()
                .putString("mode", v.mode.name)
                .putLong("startAt", v.startAt)
                .putLong("quitDay", v.quitDay)
                .putInt("perDay", v.perDay)
                .putInt("packPrice", v.packPrice)
                .putInt("perPack", v.perPack)
                .putInt("smokedMonths", v.smokedMonths)
                .apply()
        }

    var reason: String
        get() = p.getString("reason", "") ?: ""
        set(v) = p.edit().putString("reason", v).apply()

    var goalName: String
        get() = p.getString("goalName", "") ?: ""
        set(v) = p.edit().putString("goalName", v).apply()

    var goalPrice: Long
        get() = p.getLong("goalPrice", 0)
        set(v) = p.edit().putLong("goalPrice", v).apply()

    var entries: List<Entry>
        get() = Logic.decode(p.getString("entries", "") ?: "")
        private set(v) = p.edit().putString("entries", Logic.encode(v)).apply()

    fun add(kind: Kind, trigger: String) {
        entries = entries + Entry(System.currentTimeMillis(), kind, trigger)
    }

    fun remove(entry: Entry) {
        entries = entries - entry
    }

    fun clearEntries() {
        entries = emptyList()
    }
}
