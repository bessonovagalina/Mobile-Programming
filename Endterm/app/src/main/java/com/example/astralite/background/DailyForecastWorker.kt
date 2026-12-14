package com.example.astralite.background

import android.content.Context
import com.example.astralite.domain.model.ForecastHighlight
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.astralite.data.repository.AuthRepository
import com.example.astralite.data.repository.ForecastRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.time.LocalDate

class DailyForecastWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString(ForecastNotifications.UID) ?: return Result.failure()
        fun active() = FirebaseAuth.getInstance().currentUser?.uid == uid &&
            ForecastNotifications.enabled(applicationContext, uid) && ForecastNotifications.allowed(applicationContext)
        if (!active()) return Result.success(workDataOf("message" to "Notifications disabled or signed out"))
        return try {
            val profile = AuthRepository().getProfile()
            if (profile.uid != uid || !active()) return Result.success()
            if (profile.birthDate.isBlank() || profile.birthCity.isBlank() || profile.latitude == null ||
                profile.longitude == null || profile.timezone.isBlank() || (profile.timeKnown && profile.birthTime.isBlank())) {
                return Result.failure(workDataOf("message" to "Complete your birth profile first"))
            }
            val date = LocalDate.now()
            // Reuse today's valid Room entry, or fetch from Retrofit and persist it before notifying.
            val result = ForecastRepository(applicationContext).load(profile, false, date, false)
            if (!active()) return Result.success()
            val theme = ForecastHighlight.from(result.data)
            val sent = ForecastNotifications.notifyReady(applicationContext, uid, date, theme)
            Result.success(workDataOf("message" to if (sent) "Today's forecast is saved. Daily alert delivered or already sent." else "Forecast saved. Notifications are disabled."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!active()) return Result.success()
            val permanent = e is HttpException && e.code() in listOf(400, 401, 403, 404)
            if (!permanent && runAttemptCount < 3) Result.retry()
            else Result.failure(workDataOf("message" to "Could not update forecast. Open the app and retry."))
        }
    }
}
