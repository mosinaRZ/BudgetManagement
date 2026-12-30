package ir.hamedan.budgetmanagement.data.export

import androidx.annotation.StringRes
import ir.hamedan.budgetmanagement.R
import java.util.Calendar

enum class ExportPeriod(@StringRes val titleRes: Int) {
    CURRENT_MONTH(R.string.export_period_current_month),
    ONE_MONTH(R.string.export_period_last_1_month),
    TWO_MONTHS(R.string.export_period_last_2_months),
    THREE_MONTHS(R.string.export_period_last_3_months),
    SIX_MONTHS(R.string.export_period_last_6_months),
    ONE_YEAR(R.string.export_period_last_1_year)
}

data class DateRange(val startMillis: Long, val endMillis: Long)

object ExportPeriodCalculator {
    fun resolve(period: ExportPeriod): DateRange {
        val end = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }

        when (period) {
            ExportPeriod.CURRENT_MONTH -> start.set(Calendar.DAY_OF_MONTH, 1)
            ExportPeriod.ONE_MONTH -> start.add(Calendar.MONTH, -1)
            ExportPeriod.TWO_MONTHS -> start.add(Calendar.MONTH, -2)
            ExportPeriod.THREE_MONTHS -> start.add(Calendar.MONTH, -3)
            ExportPeriod.SIX_MONTHS -> start.add(Calendar.MONTH, -6)
            ExportPeriod.ONE_YEAR -> start.add(Calendar.YEAR, -1)
        }

        return DateRange(start.timeInMillis, end.timeInMillis)
    }
}