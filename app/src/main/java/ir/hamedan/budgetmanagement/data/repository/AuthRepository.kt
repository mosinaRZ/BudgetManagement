package ir.hamedan.budgetmanagement.data.repository

import ir.hamedan.budgetmanagement.data.account.ExitResult
import ir.hamedan.budgetmanagement.data.account.UnsyncedChoice
import ir.hamedan.budgetmanagement.data.network.AuthApi

interface AuthRepository {
    suspend fun requestOtp(destination: String, channel: String, purpose: String): Result<AuthApi.OtpResponse>
    /**
     * @param restoreAccount pass `true` only after the server answered ACCOUNT_DELETED and the user
     * agreed to recover the account (possible during the server's grace period).
     * @param discardGuestData pass `true` only when the user chose to delete the guest workspace
     * on this device instead of moving it into the account. Applied after the credentials are
     * verified, so a wrong password never deletes anything.
     */
    suspend fun login(
        identifier: String,
        password: String,
        restoreAccount: Boolean = false,
        discardGuestData: Boolean = false,
        discardUnsynced: Boolean = false
    ): Result<Unit>
    suspend fun register(input: RegistrationInput, discardUnsynced: Boolean = false): Result<RegistrationResult>
    suspend fun prepareRecovery(challengeId: String, otpCode: String, recoveryKey: String): Result<AuthApi.RecoveryPreparation>
    suspend fun resetPassword(
        recoverySessionToken: String,
        newPassword: String,
        recoveryKey: String,
        recoveryKeyEnvelope: String,
        recoveryKeyNonce: String,
        kdfSalt: String,
        userId: String,
        discardUnsynced: Boolean = false
    ): Result<Unit>
    /** Changes the password of the signed-in account; other sessions are revoked server-side. */
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    /**
     * Signs out. With [UnsyncedChoice.ASK] nothing is changed while local-only changes exist;
     * the result then carries their number so the user can decide.
     */
    suspend fun logout(choice: UnsyncedChoice = UnsyncedChoice.ASK): Result<ExitResult>

    /**
     * Soft-deletes the signed-in account on the server (isDeleted=true, restorable for a grace
     * period) after re-verifying [password], then removes everything this device holds for it:
     * session, encrypted local data, data key and local-unlock credentials.
     */
    suspend fun deleteAccount(password: String): Result<Unit>

    /**
     * Leaves the current account before signing in to another one or opening the guest
     * workspace. Never wipes unsynced data unless [choice] is [UnsyncedChoice.DISCARD].
     */
    suspend fun leaveAccount(choice: UnsyncedChoice = UnsyncedChoice.ASK): Result<ExitResult>
    fun isAuthenticated(): Boolean

    data class RegistrationResult(
        val recoveryKey: String,
        val recoveryRequired: Boolean
    )

    data class RegistrationInput(
        val phoneNumber: String,
        val password: String,
        val otpChallengeId: String,
        val otpCode: String
    )
}