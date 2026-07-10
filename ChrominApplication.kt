package ir.samaenergy.chromin

import android.app.Application
import ir.samaenergy.chromin.data.db.ChrominDatabase
import ir.samaenergy.chromin.data.repository.ReportRepository

class ChrominApplication : Application() {
    lateinit var repository: ReportRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = ChrominDatabase.getInstance(this)
        repository = ReportRepository(db.reportDao())
    }
}
