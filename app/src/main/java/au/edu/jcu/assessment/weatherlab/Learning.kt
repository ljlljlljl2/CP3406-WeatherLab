package au.edu.jcu.assessment.weatherlab

import java.util.Locale

enum class Metric(val label: String, val unit: String, val prompt: String) {
    TEMPERATURE("Temperature", "°C", "Which city is warmer?"),
    WIND("Wind speed", "km/h", "Which city has faster wind?"),
    HUMIDITY("Humidity", "%", "Which city has higher relative humidity?");

    fun format(value: Double): String = String.format(Locale.US, "%.1f %s", value, unit)
}

enum class City(val label: String, val latitude: Double, val longitude: Double) {
    SINGAPORE("Singapore", 1.3521, 103.8198),
    TOWNSVILLE("Townsville", -19.259, 146.8169),
    CAIRNS("Cairns", -16.9186, 145.7781)
}

data class Reading(val city: City, val temperature: Double, val wind: Double, val humidity: Double) {
    fun value(metric: Metric): Double = when (metric) {
        Metric.TEMPERATURE -> temperature
        Metric.WIND -> wind
        Metric.HUMIDITY -> humidity
    }
}

enum class Answer(val label: String) {
    FIRST("First city"), SECOND("Second city"), TIE("Same value")
}

data class Question(val metric: Metric, val first: Reading, val second: Reading) {
    private fun displayedValue(reading: Reading) = metric.format(reading.value(metric)).substringBefore(" ").toBigDecimal()
    val correct: Answer
        get() = when (displayedValue(first).compareTo(displayedValue(second))) {
            1 -> Answer.FIRST
            -1 -> Answer.SECOND
            else -> Answer.TIE
        }

    fun label(answer: Answer): String = when (answer) {
        Answer.FIRST -> first.city.label
        Answer.SECOND -> second.city.label
        Answer.TIE -> answer.label
    }

    fun explanation(): String =
        "${metric.label}: ${first.city.label} has ${metric.format(first.value(metric))} and " +
            "${second.city.label} has ${metric.format(second.value(metric))}. Answer: ${label(correct)}."
}

val sampleReadings = listOf(
    Reading(City.SINGAPORE, 29.0, 10.0, 78.0),
    Reading(City.TOWNSVILLE, 31.0, 19.0, 58.0),
    Reading(City.CAIRNS, 27.0, 12.0, 78.0)
)
