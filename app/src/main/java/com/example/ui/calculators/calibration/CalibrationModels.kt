package com.example.ui.calculators.calibration

import java.util.UUID

/**
 * Represents a known standard calibration point.
 * @param id Unique identifier for the point
 * @param x Concentration (Standard independent variable)
 * @param y Instrument response, absorbance, or peak area (dependent variable)
 */
data class DataPoint(
    val id: String = UUID.randomUUID().toString(),
    val x: Double,
    val y: Double
)

/**
 * Represents an unknown sample whose concentration (X) is to be determined from its response (Y).
 * @param id Unique identifier
 * @param responseY Measured instrument response (Y)
 * @param calculatedX Determined concentration using X = (Y - intercept) / slope
 */
data class UnknownSample(
    val id: String = UUID.randomUUID().toString(),
    val responseY: Double,
    val calculatedX: Double? = null
)

/**
 * Results from ordinary least squares linear regression: y = m*x + b
 */
data class RegressionResult(
    val slope: Double,
    val intercept: Double,
    val rSquared: Double,
    val count: Int
)
