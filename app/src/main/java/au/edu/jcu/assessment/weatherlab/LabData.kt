package au.edu.jcu.assessment.weatherlab

import android.app.Application
import androidx.room.*
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

@Entity(tableName = "attempts")
data class Attempt(@PrimaryKey val id: String, val metric: String, val correct: Boolean)

data class TopicStats(val metric: String, val attempts: Int, val correct: Int)

@Dao
interface ProgressDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(attempt: Attempt)

    @Query("SELECT metric, COUNT(*) AS attempts, SUM(CASE WHEN correct THEN 1 ELSE 0 END) AS correct FROM attempts GROUP BY metric")
    fun stats(): Flow<List<TopicStats>>

    @Query("DELETE FROM attempts")
    suspend fun clear()
}

@Database(entities = [Attempt::class], version = 1, exportSchema = false)
abstract class LabDatabase : RoomDatabase() {
    abstract fun progress(): ProgressDao
}

data class Forecast(val current: Current?)
data class Current(
    @SerializedName("temperature_2m") val temperature: Double?,
    @SerializedName("wind_speed_10m") val wind: Double?,
    @SerializedName("relative_humidity_2m") val humidity: Double?
)

interface WeatherApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") fields: String = "temperature_2m,wind_speed_10m,relative_humidity_2m"
    ): Forecast
}

interface LabRepository {
    val stats: Flow<List<TopicStats>>
    suspend fun record(attempt: Attempt)
    suspend fun clear()
    suspend fun fetch(first: City, second: City): Pair<Reading, Reading>
}

class LocalLabRepository(private val dao: ProgressDao, private val api: WeatherApi) : LabRepository {
    override val stats = dao.stats()
    override suspend fun record(attempt: Attempt) = dao.insert(attempt)
    override suspend fun clear() = dao.clear()

    override suspend fun fetch(first: City, second: City) = coroutineScope {
        val firstReading = async { read(first) }
        val secondReading = async { read(second) }
        firstReading.await() to secondReading.await()
    }

    private suspend fun read(city: City): Reading {
        val current = api.forecast(city.latitude, city.longitude).current
            ?: throw IOException("Missing current conditions")
        val temperature = current.temperature ?: throw IOException("Missing temperature")
        val wind = current.wind ?: throw IOException("Missing wind speed")
        val humidity = current.humidity ?: throw IOException("Missing humidity")
        if (!temperature.isFinite() || !wind.isFinite() || wind < 0 || humidity !in 0.0..100.0) {
            throw IOException("Invalid reading")
        }
        return Reading(city, temperature, wind, humidity)
    }
}

class WeatherLabApp : Application() {
    val repository: LabRepository by lazy {
        val db = Room.databaseBuilder(this, LabDatabase::class.java, "progress.db").build()
        val api = Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApi::class.java)
        LocalLabRepository(db.progress(), api)
    }
}
