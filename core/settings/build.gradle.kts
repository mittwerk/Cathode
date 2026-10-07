/*
 * Copyright (c) 2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

plugins {
    alias(libs.plugins.cathode.android.library)
    alias(libs.plugins.cathode.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "dev.taureg.cathode.core.settings"
    testFixtures {
        enable = true
    }
}

dependencies {
    implementation(libs.arrow.core)
    implementation(platform(libs.arrow.stack))
    implementation(libs.datastore.preferences)
    implementation(libs.ktor.client.core)
    implementation(libs.okhttp)
    implementation(libs.timber)
    implementation(project(":core:common"))
    implementation(project(":core:domain"))
    implementation(project(":tor"))

    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test)
}
