package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.utils.viewModelErrorHandler
import ir.hamedan.budgetmanagement.utils.ErrorMessages
import ir.hamedan.budgetmanagement.utils.rethrowIfCancelled
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import kotlinx.coroutines.flow.Flow
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepository
import ir.hamedan.budgetmanagement.domain.usecase.DebtCreditUseCase
import ir.hamedan.budgetmanagement.utils.DateUtils
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ir.hamedan.budgetmanagement.domain.ledger.DebtSnapshot
import ir.hamedan.budgetmanagement.domain.ledger.LedgerError
import ir.hamedan.budgetmanagement.domain.ledger.LedgerException
import ir.hamedan.budgetmanagement.domain.ledger.LedgerText
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.utils.message
import java.util.concurrent.ConcurrentHashMap

class DebtCreditViewModel(
    private val debtCreditRepository: DebtCreditRepository,
    private val ledger: MoneyLedger,
    private val environment: AppEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val useCase: DebtCreditUseCase
) : ViewModel() {

    val debtCreditList: StateFlow<List<DebtCreditEntity>> = debtCreditRepository.getAllDebtCredits()
        .map { list ->
            list.map { item ->
                checkDueDateNotifications(item)
                item
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _errorMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errorMessage: SharedFlow<String> = _errorMessage

    /** Last line of defence: an unexpected failure becomes a localized message, never a crash. */
    private val errorHandler = viewModelErrorHandler({ environment.isPersian }, "DebtCreditVM") { _errorMessage.tryEmit(it) }


    /** یک بدهی/طلب را با شناسه می‌خواند (برای صفحه‌ی ویرایش)؛ اگر پیدا نشد null. */
    suspend fun findDebtCredit(id: String): DebtCreditEntity? = debtCreditRepository.getById(id)

    fun findNameMatches(personName: String): List<DebtCreditEntity> {
        val normalizedName = personName.trim()
        if (normalizedName.isBlank()) return emptyList()
        return debtCreditList.value.filter {
            it.personName.trim().equals(normalizedName, ignoreCase = true)
        }
    }

    /**
     * [onResult] با `true` فقط وقتی صدا زده می‌شود که مورد واقعاً ذخیره شده باشد (برای شیت موفقیت)،
     * و با `false` وقتی ذخیره به‌خاطر خطای شناخته‌شده انجام نشده است.
     */
    fun saveOrUpdate(
        id: String? = null, type: String, personName: String, totalAmount: Double,
        isMonthly: Boolean, monthlyAmount: Double, dueDay: Int, oneTimeDueDateMillis: Long,
        note: String?, addToBalance: Boolean = true, forceDuplicateName: Boolean = false,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            val isEdit = id != null
            val normalizedName = personName.trim()
            val normalizedNote = note?.trim().orEmpty()
            val totalAmountStored = ir.hamedan.budgetmanagement.data.money.MoneyContract.fromInput(totalAmount)
            val monthlyAmountStored = if (isMonthly) ir.hamedan.budgetmanagement.data.money.MoneyContract.fromInput(monthlyAmount) else 0L
            val duplicate = !forceDuplicateName && debtCreditList.value.any { existing ->
                existing.id != id &&
                        existing.type == type &&
                        existing.personName.trim().equals(normalizedName, ignoreCase = true) &&
                        existing.totalAmount == totalAmountStored &&
                        existing.isMonthly == isMonthly &&
                        existing.monthlyAmount == monthlyAmountStored &&
                        (!isMonthly || existing.dueDay == dueDay) &&
                        (isMonthly || existing.dueDateMillis == oneTimeDueDateMillis) &&
                        existing.note.orEmpty().trim().equals(normalizedNote, ignoreCase = true)
            }
            if (duplicate) {
                val isPersian = environment.isPersian
                _errorMessage.emit(
                    environment.text(R.string.debt_credit_view_model_a_debt_receivable_with_the)
                )
                onResult(false)
                return@launch
            }
            runCatching {
                useCase.saveOrUpdate(
                    id,
                    type,
                    personName,
                    totalAmount,
                    isMonthly,
                    monthlyAmount,
                    dueDay,
                    oneTimeDueDateMillis,
                    note,
                    addToBalance
                )
            }
                .onSuccess { entity ->
                    onResult(true)
                    environment.notify(
                        NotificationType.DEBT_ADD,
                        if (isEdit) "WARNING" else "SUCCESS",
                        if (isEdit) "ویرایش بدهی/طلب" else "ثبت بدهی/طلب جدید",
                        if (isEdit) "Record Updated" else "New Record Added",
                        if (isEdit) "اطلاعات «$personName» ویرایش شد." else "مورد جدید برای «$personName» ثبت گردید.",
                        if (isEdit) "Record for '$personName' updated." else "New record for '$personName' created.",
                        "DEBT_SAVE_${entity.id}_${System.currentTimeMillis()}"
                    )
                    if (!isEdit && addToBalance) environment.refreshBalanceWidget()
                }
                .onFailure {
                    it.rethrowIfCancelled()
                    _errorMessage.emit(describe(it))
                    onResult(false)
                }
        }
    }

    /** [onResult] `true` یعنی پرداخت/دریافت واقعاً ثبت شده است. */
    private val snapshots = ConcurrentHashMap<String, DebtSnapshot>()

    private fun describe(error: Throwable): String =
        if (error is LedgerException) environment.ledgerMessage(error)
        else ErrorMessages.of(error, environment.isPersian)

    /** Runs one ledger operation and reports its outcome; the ledger makes all checks atomically. */
    private fun runLedger(onResult: (Boolean) -> Unit = {}, operation: suspend () -> Unit) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            runCatching { operation() }
                .onSuccess {
                    onResult(true)
                    environment.refreshBalanceWidget()
                }
                .onFailure {
                    it.rethrowIfCancelled()
                    _errorMessage.emit(describe(it))
                    onResult(false)
                }
        }
    }

    private fun paymentText(item: DebtCreditEntity, reverse: Boolean, note: String = "ثبت و اصلاح واریزی بدهی و طلب"): LedgerText {
        val isDebt = item.type == "DEBT"
        val title = if (!reverse) {
            if (isDebt) "پرداخت بدهی به: ${item.personName}" else "دریافت طلب از: ${item.personName}"
        } else {
            if (isDebt) "اصلاح/برداشت از پرداخت بدهی: ${item.personName}"
            else "اصلاح/برداشت از دریافت طلب: ${item.personName}"
        }
        return LedgerText(title, note)
    }

    private suspend fun item(id: String): DebtCreditEntity =
        debtCreditRepository.getById(id) ?: throw LedgerException(LedgerError.NOT_FOUND)

    fun deposit(id: String, amount: Long, onResult: (Boolean) -> Unit = {}) =
        runLedger(onResult) { ledger.pay(id, amount, paymentText(item(id), reverse = false)) }

    fun withdraw(id: String, amount: Long, onResult: (Boolean) -> Unit = {}) =
        runLedger(onResult) { ledger.adjust(id, amount, paymentText(item(id), reverse = true)) }

    fun payments(id: String): Flow<List<DebtPaymentEntity>> = debtCreditRepository.observePayments(id)

    /**
     * Records a payment of an installment plan. The transaction title says which installments it
     * covered, so the history reads "installment 3 of 10" instead of a bare amount.
     */
    fun payInstallment(id: String, amount: Long, onResult: (Boolean) -> Unit = {}) =
        runLedger(onResult) { recordInstallmentPayment(item(id), amount) }

    private suspend fun recordInstallmentPayment(item: DebtCreditEntity, amount: Long) {
        val schedule = InstallmentSchedule.of(item)
        fun n(value: Int) =
            if (environment.isPersian) TransactionShareFormatter.toPersianDigits(value.toString()) else value.toString()
        val base = paymentText(item, reverse = false)
        val detail = schedule?.coverage(amount)?.let { coverage ->
            val count = n(schedule.count)
            val done = coverage.completed
            when {
                !done.isEmpty() && done.first == done.last ->
                    environment.text(R.string.installment_note_one, n(done.first), count)
                !done.isEmpty() -> environment.text(R.string.installment_note_range, n(done.first), n(done.last), count)
                coverage.partialNumber != null ->
                    environment.text(R.string.installment_note_partial, n(coverage.partialNumber ?: 0), count)
                else -> null
            }
        }
        val text = if (detail == null) base else LedgerText("${base.title} ($detail)", detail)
        ledger.pay(item.id, amount, text)
    }

    /** Pays whatever is left of the first unpaid installment (due-date reminder). */
    fun payNextInstallment(id: String) = runLedger {
        val item = item(id)
        val amount = InstallmentSchedule.of(item)?.amountFor(1) ?: 0L
        if (amount > 0L) recordInstallmentPayment(item, amount)
    }

    fun undoLastPayment(id: String) = runLedger { ledger.undoLastPayment(id) }

    fun softDelete(item: DebtCreditEntity) = runLedger {
        ledger.deleteDebt(item.id)?.let { snapshots[item.id] = it }
    }

    fun restore(item: DebtCreditEntity) = runLedger {
        snapshots.remove(item.id)?.let { ledger.restoreDebt(it) }
    }

    fun commitDelete(id: String) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            environment.notify(
                notificationType = NotificationType.DEBT_DELETE,
                type = "ERROR",
                titleFa = "حذف بدهی/طلب",
                titleEn = "Record Deleted",
                descFa = "اطلاعات با موفقیت حذف گردید.",
                descEn = "Record was successfully deleted.",
                tag = "DEBT_DELETE_${id}_${System.currentTimeMillis()}"
            )
        }
    }

    fun toggleSettled(id: String, currentStatus: Boolean) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            val item = debtCreditList.value.find { it.id == id } ?: return@launch
            val newStatus = !currentStatus
            runCatching {
                if (newStatus) ledger.settle(id, true, paymentText(item, reverse = false))
                else ledger.unsettle(id)
            }.onFailure {
                it.rethrowIfCancelled()
                _errorMessage.emit(describe(it))
                return@launch
            }
            environment.refreshBalanceWidget()

            val statusFa = if (newStatus) "تسویه شد" else "از حالت تسویه خارج شد"
            val statusEn = if (newStatus) "Settled" else "Unsettled"

            environment.notify(
                notificationType = NotificationType.DEBT_SETTLE,
                type = if (newStatus) "SUCCESS" else "WARNING",
                titleFa = "تغییر وضعیت تسویه",
                titleEn = "Settlement Status Changed",
                descFa = "وضعیت «${item.personName}» به «$statusFa» تغییر یافت.",
                descEn = "Status of '${item.personName}' changed to $statusEn.",
                tag = "DEBT_SETTLE_${id}_${System.currentTimeMillis()}"
            )
        }
    }

    fun settleWithRemainingBalance(id: String) {
        settleDueReminder(id)
    }

    fun settleDueReminder(id: String) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            val item = debtCreditList.value.find { it.id == id } ?: return@launch
            val isDebt = item.type == "DEBT"
            val hadRemaining = item.totalAmount > item.paidAmount
            runCatching {
                ledger.settle(id, true, paymentText(item, reverse = false, note = "تسویه از طریق یادآوری سررسید"))
            }.onFailure {
                it.rethrowIfCancelled()
                _errorMessage.emit(describe(it))
                return@launch
            }
            if (!hadRemaining) return@launch
            environment.refreshBalanceWidget()

            val titleFa = if (isDebt) "پرداخت بدهی" else "دریافت طلب"
            val titleEn = if (isDebt) "Debt Payment" else "Credit Received"
            val descFa = "«${item.personName}» با موفقیت تسویه شد."
            val descEn = "'${item.personName}' was fully settled."

            environment.notify(
                notificationType = NotificationType.DEBT_DUE_SETTLE,
                type = "SUCCESS",
                titleFa = titleFa,
                titleEn = titleEn,
                descFa = descFa,
                descEn = descEn,
                tag = "DEBT_DUE_SETTLE_${id}_${System.currentTimeMillis()}"
            )
        }
    }

    fun updateDueDate(id: String, newDueDateMillis: Long) {
        viewModelScope.launch(ioDispatcher + errorHandler) {
            val item = debtCreditList.value.find { it.id == id } ?: return@launch
            useCase.updateDueDate(item, newDueDateMillis)

            environment.notify(
                notificationType = NotificationType.DEBT_DUE_DATE_CHANGE,
                type = "WARNING",
                titleFa = "تغییر تاریخ سررسید",
                titleEn = "Due Date Changed",
                descFa = "تاریخ سررسید «${item.personName}» تغییر یافت.",
                descEn = "Due date for '${item.personName}' was changed.",
                tag = "DEBT_DUE_CHANGE_${id}_${System.currentTimeMillis()}"
            )
        }
    }

    private fun checkDueDateNotifications(item: DebtCreditEntity) {
        if (item.isSettled || item.dueDateMillis <= 0) return

        val now = System.currentTimeMillis()
        val daysLeft = DateUtils.daysUntil(item.dueDateMillis, now).toInt()

        if (daysLeft in listOf(1, 3, 7)) {
            val tag = "DEBT_DUE_REMINDER_${daysLeft}_${item.id}"
            val isDebt = item.type == "DEBT"
            val titleFa = if (isDebt) "یادآوری موعد بدهی ⚠️" else "یادآوری موعد طلب 🪙"
            val titleEn = if (isDebt) "Debt Due Reminder" else "Credit Due Reminder"

            val descFa = if (isDebt) {
                "تنها $daysLeft روز تا سررسید بدهی به «${item.personName}» باقی مانده است."
            } else {
                "تنها $daysLeft روز تا موعد دریافت طلب از «${item.personName}» باقی مانده است."
            }

            val descEn = "Only $daysLeft days left until due date for '${item.personName}'."

            environment.notify(
                notificationType = NotificationType.DEBT_DUE_REMINDER,
                type = "WARNING",
                titleFa = titleFa,
                titleEn = titleEn,
                descFa = descFa,
                descEn = descEn,
                tag = tag
            )
        }
    }


}