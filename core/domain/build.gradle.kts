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
}

android {
    namespace = "dev.taureg.cathode.core.domain"
    testFixtures {
        enable = true
    }
}

dependencies {
    api(libs.androidx.paging.common)
    api(libs.javax.inject)
    api(libs.arrow.core)
    api(libs.kotlinx.coroutines.android)
    api(platform(libs.arrow.stack))
    api(project(":core:common"))
    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
}

