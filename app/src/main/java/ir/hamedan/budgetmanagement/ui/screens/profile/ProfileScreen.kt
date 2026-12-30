package ir.hamedan.budgetmanagement.ui.screens.profile

import ir.hamedan.budgetmanagement.R
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.navigationBarBottom

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppBarIconSlot

import ir.hamedan.budgetmanagement.ui.components.AppBackTopBar

import androidx.activity.compose.BackHandler
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.showInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.data.local.models.UserEntity
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.screens.settings.ChangePasswordDialog
import ir.hamedan.budgetmanagement.ui.screens.guest.GuestPasscodeDialog
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/* ────────────────────────────────────────────────────────────────────────────
 *  Profile screen
 *
 *  Design idea: the profile is an "identity card" whose single memorable element
 *  is a segmented ring around the avatar. The ring has exactly five arcs, one per
 *  profile section (first name, last name, gender, birth date, date of birth).
 *  Arcs light up one after another when the screen opens and whenever a section
 *  gets completed, so the ring replaces the old, duplicated "x of 5" cards.
 *  Everything else stays quiet: grouped frosted sheets that reuse the card
 *  language of Settings and the auth screens, one floating save bar that only
 *  exists while there are unsaved edits.
 * ──────────────────────────────────────────────────────────────────────────── */

internal enum class GenderOption(val value: String) {
    MALE("male"), FEMALE("female"), PREFER_NOT_TO_SAY("prefer_not_to_say")
}

/** The five sections that make up the completion ring, in ring order. */
internal enum class ProfileStep { FIRST_NAME, LAST_NAME, GENDER, BIRTH_DATE }

internal const val ITEM_HERO = "hero"

internal const val ITEM_PERSONAL = "personal"

internal const val ITEM_CONTACT = "contact"

internal const val ITEM_SECURITY = "security"

/* ───────────────────────────── Form state ───────────────────────────────── */

internal data class FormSnapshot(
    val first: String = "",
    val last: String = "",
    val gender: String = "",
    val birth: String? = null
)

/**
 * Holds the editable fields and remembers the last values they were synced with, so the
 * screen can tell real unsaved edits apart from a background refresh. A refresh never
 * overwrites what the person is typing.
 */
@Stable
internal class ProfileFormState {
    var firstName by mutableStateOf("")
    var lastName by mutableStateOf("")
    var gender by mutableStateOf("")
    var birthDate by mutableStateOf<String?>(null)

    private var base by mutableStateOf(FormSnapshot())
    private var seeded = false

    private val current: FormSnapshot
        get() = FormSnapshot(firstName.trim(), lastName.trim(), gender, birthDate.normalized())

    val isDirty: Boolean get() = current != base

    /** Saving only needs one filled field: nothing has to be complete to keep what was entered. */
    val isValid: Boolean
        get() = firstName.isNotBlank() || lastName.isNotBlank() ||
                gender.isNotBlank() || !birthDate.isNullOrBlank()

    fun sync(user: UserEntity) {
        val incoming = FormSnapshot(
            first = user.firstName.trim(),
            last = user.lastName.trim(),
            // Anything that is not one of the three answers stays blank (= not answered yet).
            gender = user.gender.takeIf { g -> GenderOption.entries.any { it.value == g } }.orEmpty(),
            birth = user.birthDate.normalized()
        )
        // Saving makes the form equal to the incoming profile, so that case re-bases too.
        if (!seeded || !isDirty || current == incoming) {
            load(incoming)
            seeded = true
        }
    }

    fun discard() = load(base)

    /** Called when a save succeeded: the form is the new baseline, whatever the server echoes back. */
    fun markSaved() {
        base = current
    }

    private fun load(snapshot: FormSnapshot) {
        firstName = snapshot.first
        lastName = snapshot.last
        gender = snapshot.gender
        birthDate = snapshot.birth
        base = snapshot
    }

    companion object {
        val Saver: Saver<ProfileFormState, Any> = listSaver(
            save = {
                listOf(
                    it.firstName, it.lastName, it.gender, it.birthDate.orEmpty(),
                    it.base.first, it.base.last, it.base.gender, it.base.birth.orEmpty(),
                    it.seeded
                )
            },
            restore = { saved ->
                ProfileFormState().apply {
                    firstName = saved[0] as String
                    lastName = saved[1] as String
                    gender = saved[2] as String
                    birthDate = (saved[3] as String).normalized()
                    base = FormSnapshot(
                        saved[4] as String,
                        saved[5] as String,
                        saved[6] as String,
                        (saved[7] as String).normalized()
                    )
                    seeded = saved[8] as Boolean
                }
            }
        )
    }
}

internal fun String?.normalized(): String? = this?.takeIf { it.isNotBlank() }

/* ─────────────────────────────── Screen ─────────────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onForgotPassword: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val app = context.applicationContext as BudgetApp
    val viewModel: ProfileViewModel = viewModel(factory = app.container.viewModelFactory())
    val state by viewModel.state.collectAsState()
    val user = state.user
    val isPersian = isPersianLocale()
    val scope = rememberCoroutineScope()

    val form = rememberSaveable(saver = ProfileFormState.Saver) {
        ProfileFormState().also { f -> user?.let(f::sync) }
    }
    LaunchedEffect(user) { user?.let(form::sync) }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showGenderSheet by rememberSaveable { mutableStateOf(false) }
    var showChangePassword by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val snackbarHost = remember { SnackbarHostState() }
    val firstNameFocus = remember { FocusRequester() }
    val lastNameFocus = remember { FocusRequester() }

    // Completion is measured on what is saved, so the ring moves when a save succeeds.
    val steps = remember(user) {
        listOf(
            !user?.firstName.isNullOrBlank(),
            !user?.lastName.isNullOrBlank(),
            ProfileCompletion.isGenderAnswered(user?.gender),
            !user?.birthDate.isNullOrBlank(),
        )
    }
    val completion = steps.count { it }

    val requestBack: () -> Unit = {
        if (form.isDirty) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }
    BackHandler(enabled = form.isDirty) { showDiscardDialog = true }

    // One-shot profile-save confirmations.
    val notice = state.notice
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        if (notice == ProfileNotice.PROFILE_SAVED) form.markSaved()
        snackbarHost.showInfo(
            resources.getString(R.string.profile_changes_saved)
        )
        viewModel.consumeNotice()
    }

    val error = state.error
    LaunchedEffect(error) {
        if (error != null) {
            snackbarHost.showError(error)
            viewModel.clearError()
        }
    }

    fun focusName(target: FocusRequester) {
        scope.launch {
            listState.animateScrollToItem(1)
            runCatching { target.requestFocus() }
        }
    }

    // This screen is not inside a Surface/Scaffold, so Compose's default content color
    // (black) would apply to every Text/Icon without an explicit color. In dark mode that
    // made the titles unreadable, so the content color is set to the theme's onSurface.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize().imePadding()) {
            AuroraBackground()

            Column(Modifier.fillMaxSize()) {
                ProfileTopBar(
                    isPersian = isPersian,
                    isRefreshing = state.isLoading,
                    onBack = requestBack,
                    onRefresh = viewModel::refresh
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().scrollEdgeFade(top = AppSpacing.Lg).padding(horizontal = AppDimens.ScreenHorizontal),
                    contentPadding = PaddingValues(
                        top = AppSpacing.Sm,
                        bottom = navigationBarBottom() + ProfileSaveBarClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.Xl)
                ) {
                    item(key = ITEM_HERO) {
                        ProfileHero(
                            firstName = form.firstName,
                            lastName = form.lastName,
                            steps = steps,
                            completion = completion,
                            isPersian = isPersian,
                            onStepClick = { step ->
                                when (step) {
                                    ProfileStep.FIRST_NAME -> focusName(firstNameFocus)
                                    ProfileStep.LAST_NAME -> focusName(lastNameFocus)
                                    ProfileStep.GENDER -> showGenderSheet = true
                                    ProfileStep.BIRTH_DATE -> showDatePicker = true
                                }
                            }
                        )
                    }

                    item(key = ITEM_PERSONAL) {
                        PersonalInfoSheet(
                            form = form,
                            isPersian = isPersian,
                            firstNameFocus = firstNameFocus,
                            lastNameFocus = lastNameFocus,
                            onGenderClick = { showGenderSheet = true },
                            onBirthClick = { showDatePicker = true }
                        )
                    }

                    // A guest has no account and no phone number, so there is nothing to show here.
                    if (!viewModel.isGuest) {
                        item(key = ITEM_CONTACT) {
                            ContactSheet(phone = user?.phoneNumber.orEmpty(), isPersian = isPersian)
                        }
                    }

                    item(key = ITEM_SECURITY) {
                        ProfileSheet(
                            title = resources.getString(R.string.profile_account_security),
                            subtitle = resources.getString(R.string.profile_manage_your_password_and_account)
                        ) {
                            ProfileRow(
                                icon = Icons.Default.LockReset,
                                label = if (viewModel.isGuest) {
                                    resources.getString(R.string.guest_dialogs_change_guest_passcode)
                                } else {
                                    resources.getString(R.string.profile_change_or_forgot_password)
                                },
                                value = if (viewModel.isGuest) {
                                    resources.getString(R.string.profile_set_or_change_the_passcode)
                                } else {
                                    resources.getString(R.string.profile_change_your_current_password_or)
                                },
                                valueIsHint = true,
                                onClick = { showChangePassword = true }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppSnackbarHost(hostState = snackbarHost, isPersian = isPersian, modifier = Modifier.padding(horizontal = AppDimens.SnackbarHorizontal))
                AnimatedVisibility(
                    visible = form.isDirty,
                    enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150))
                ) {
                    SaveBar(
                        isPersian = isPersian,
                        isSaving = state.isSaving,
                        canSave = form.isValid && !state.isSaving,
                        onDiscard = form::discard,
                        onSave = { viewModel.saveProfile(form.firstName, form.lastName, form.gender, form.birthDate) }
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showGenderSheet) {
        GenderSheet(
            isPersian = isPersian,
            selected = form.gender,
            onSelect = { form.gender = it },
            onDismiss = { showGenderSheet = false }
        )
    }

    if (showDatePicker) {
        BirthDateSheet(
            isPersian = isPersian,
            initialIso = form.birthDate,
            onConfirm = { form.birthDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showChangePassword && viewModel.isGuest) {
        GuestPasscodeDialog(
            isPersian = isPersian,
            hasPasscode = app.container.guestModeStore.hasPasscode(),
            onDismiss = { showChangePassword = false },
            onSubmit = { current, new ->
                runCatching {
                    val store = app.container.guestModeStore
                    if (store.hasPasscode() && !store.verifyPasscode(current)) error("Incorrect guest passcode.")
                    store.savePasscode(new)
                }
            },
            onSuccess = { showChangePassword = false }
        )
    }

    if (showChangePassword && !viewModel.isGuest) {
        ChangePasswordDialog(
            isPersian = isPersian,
            onDismiss = { showChangePassword = false },
            onSubmit = { current, new ->
                app.container.authRepository.changePassword(current, new)
            },
            onSuccess = {
                showChangePassword = false
            },
            onForgotPassword = {
                showChangePassword = false
                onForgotPassword()
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    resources.getString(R.string.profile_unsaved_changes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    resources.getString(R.string.profile_if_you_leave_now_your),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(resources.getString(R.string.profile_keep_editing))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        form.discard()
                        onBack()
                    }
                ) {
                    Text(
                        resources.getString(R.string.profile_leave_without_saving),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

/* ───────────────────────────── Top bar ──────────────────────────────────── */

@Composable
internal fun ProfileTopBar(
    isPersian: Boolean,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val resources = LocalResources.current
    AppBackTopBar(
        title = resources.getString(R.string.profile_my_profile),
        onBack = onBack,
        backContentDescription = resources.getString(R.string.add_back),
        trailing = {
            AppBarIconSlot(
                onClick = onRefresh,
                contentDescription = resources.getString(R.string.profile_refresh),
                enabled = !isRefreshing
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = resources.getString(R.string.profile_refresh)
                    )
                }
            }
        }
    )
}

/** فضای زیر لیست برای نوار ذخیره‌ی شناور (بدون nav bar سیستم). */
internal val ProfileSaveBarClearance = 108.dp

/* ────────────────────────────── Hero ────────────────────────────────────── */

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileHero(
    firstName: String,
    lastName: String,
    steps: List<Boolean>,
    completion: Int,
    isPersian: Boolean,
    onStepClick: (ProfileStep) -> Unit
) {
    val resources = LocalResources.current
    // Profile completion steps contain personal details only. Entries keep the same
    // order as ProfileStep, which is why indexing from the start is safe.
    val total = steps.size
    val fullName = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").trim()
    val countText = resources.getString(R.string.home_of_2, completion, total, persianDigits(completion.toString()), persianDigits(total.toString()))
    val statusText = resources.getString(R.string.profile_profile_sections_completed, countText)
    val message = when {
        completion == 0 -> resources.getString(R.string.profile_take_a_few_minutes_to)
        completion < 3 -> resources.getString(R.string.profile_good_start_a_few_important)
        completion < total -> resources.getString(R.string.profile_almost_there_one_more_step)
        else -> resources.getString(R.string.profile_your_profile_is_complete_enjoy)
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SegmentedAvatar(
            initials = initialsOf(resources, firstName, lastName, isPersian),
            steps = steps,
            complete = completion == total,
            description = statusText
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = fullName.ifBlank { resources.getString(R.string.profile_your_profile) },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        val missing = ProfileStep.entries.take(steps.size).filterIndexed { index, _ -> !steps[index] }
        if (missing.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                missing.forEach { step ->
                    MissingStepChip(
                        label = stepLabel(resources, step, isPersian),
                        icon = stepIcon(step),
                        onClick = { onStepClick(step) }
                    )
                }
            }
        }
    }
}

/** Avatar with a five-arc completion ring; arcs fill in sequence the first time they appear. */
@Composable
internal fun SegmentedAvatar(
    initials: String,
    steps: List<Boolean>,
    complete: Boolean,
    description: String
) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val fills = remember(steps.size) { List(steps.size) { Animatable(0f) } }
    steps.forEachIndexed { index, done ->
        LaunchedEffect(done) {
            fills[index].animateTo(
                targetValue = if (done) 1f else 0f,
                animationSpec = tween(
                    durationMillis = 520,
                    delayMillis = if (done) 140 + index * 110 else 0,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    Box(
        modifier = Modifier.size(136.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val gap = 12f
            val slice = 360f / fills.size
            fills.forEachIndexed { index, fill ->
                val start = -90f + index * slice + gap / 2
                val sweep = slice - gap
                drawArc(
                    color = track,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (fill.value > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = start,
                        sweepAngle = sweep * fill.value,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(108.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (initials.isNotEmpty()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Icon(
                    Icons.Default.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        AnimatedVisibility(
            visible = complete,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 6.dp),
            enter = scaleIn(tween(300, delayMillis = 700)) + fadeIn(tween(300, delayMillis = 700)),
            exit = scaleOut() + fadeOut()
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(3.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
internal fun MissingStepChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), shape)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
