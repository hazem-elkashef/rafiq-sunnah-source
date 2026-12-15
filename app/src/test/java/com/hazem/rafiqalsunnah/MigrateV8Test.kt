package com.hazem.rafiqalsunnah

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** ترحيل 1.4.83 (المرحلة ٨): رياض — ٤٥٦..٨٥٤ +١، و٨٥٥ يُحذف وعلاماته تروح ٨٥٨. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrateV8Test {

    private fun fresh(ctx: Context) {
        ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE).edit().clear().commit()
        // المراحل ١..٧ خلصت
        ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE).edit()
            .putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).putInt("mig_reorder_v3", 3)
            .putInt("mig_print_v4", 4).putInt("mig_swap_v5", 5).putInt("mig_riyad_v6", 6)
            .putInt("mig_umdat_v7", 7).commit()
        ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE).edit()
            .putInt("mig_split_v1", 1).commit()
        ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE).edit()
            .putInt("mig_split_v1", 1).commit()
    }

    @Test
    fun riyadNumbersMove() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        fresh(ctx)
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)

        // ٤٥٥ ما يتحركش · ٤٥٦←٤٥٧ · ٤٥٧←٤٥٨(القديم) · ٨٥٤←٨٥٥ · ٨٥٥←٨٥٨ مشغول فيتحفظ · ٨٥٦ كما هو
        sp.edit()
            .putString("b:2:455", "v455")
            .putString("b:2:456", "v456")
            .putString("b:2:457", "v457")
            .putString("b:2:854", "v854")
            .putString("b:2:855", "v855")
            .putString("b:2:858", "v858")
            .putString("b:2:856", "v856")
            .putString("b:3:60", "umdat60")
            .commit()

        q.edit()
            .putString("r:2:12:456", "q456")
            .putString("r:2:12:855", "q855")
            .putString("r:2:12:858", "q858")
            .putString("r:2:99:100", "q100")
            .commit()

        r.edit().putInt("last:2", 700).putInt("mk:2", 855).commit()

        SplitMig.run(ctx)

        assertEquals("v455", sp.getString("b:2:455", null))
        assertNull("الرقم ٤٥٦ القديم لازم يتحرك", sp.getString("b:2:456", null))
        assertEquals("حالة ٤٥٦ القديمة راحت ٤٥٧", "v456", sp.getString("b:2:457", null))
        assertEquals("حالة ٤٥٧ القديمة راحت ٤٥٨", "v457", sp.getString("b:2:458", null))
        assertEquals("حالة ٨٥٤ القديمة راحت ٨٥٥", "v854", sp.getString("b:2:855", null))
        assertEquals("v858", sp.getString("b:2:858", null))
        assertEquals("v856", sp.getString("b:2:856", null))
        assertEquals("حالة ٨٥٥ القديمة لازم تتحفظ", "v855", sp.getString("qm:2:855", null))
        assertEquals("عمدة ما يتحركش", "umdat60", sp.getString("b:3:60", null))

        assertNull("علامة ٤٥٦ القديمة لازم تتحرك", q.getString("r:2:12:456", null))
        assertEquals("علامة ٤٥٦ القديمة راحت ٤٥٧", "q456", q.getString("r:2:12:457", null))
        assertEquals("q858", q.getString("r:2:12:858", null))
        assertEquals("q855", q.getString("qm:2:12:855", null))
        assertEquals("q100", q.getString("r:2:99:100", null))

        assertEquals("آخر موضع ٧٠٠←٧٠١", 701, r.getInt("last:2", 0))
        assertEquals("العلامة ٨٥٥←٨٥٨", 858, r.getInt("mk:2", 0))
        assertEquals(8, sp.getInt("mig_riyad_v8", 0))
    }

    @Test
    fun mappingTable() {
        assertEquals(455, SplitMig.mapN8(455))
        assertEquals(457, SplitMig.mapN8(456))
        assertEquals(855, SplitMig.mapN8(854))
        assertEquals(858, SplitMig.mapN8(855))
        assertEquals(856, SplitMig.mapN8(856))
        assertEquals(1896, SplitMig.mapN8(1896))
    }
}
