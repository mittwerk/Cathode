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

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/**
 * Convention plugin for feature modules.
 * Combines: AndroidLibrary + AndroidCompose + Hilt + Orbit MVI + Arrow.
 * Feature modules depend on :core:domain and :core:designsystem.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("cathode.android.library")
                apply("cathode.android.compose")
                apply("cathode.hilt")
            }

            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

            dependencies {
                // Orbit MVI
                add("implementation", libs.findLibrary("orbit-core").get())
                add("implementation", libs.findLibrary("orbit-viewmodel").get())
                add("implementation", libs.findLibrary("orbit-compose").get())
                add("testImplementation", libs.findLibrary("orbit-test").get())

                // Arrow
                add("implementation", platform(libs.findLibrary("arrow-stack").get()))
                add("implementation", libs.findLibrary("arrow-core").get())
                add("implementation", libs.findLibrary("arrow-fx-coroutines").get())

                // Lifecycle
                add("implementation", libs.findLibrary("androidx-lifecycle-runtime-ktx").get())

                // Hilt Compose Navigation
                add("implementation", libs.findLibrary("androidx-hilt-navigation-compose").get())

                // Timber
                add("implementation", libs.findLibrary("timber").get())

                // Testing
                add("testImplementation", dependencies.testFixtures(project(":core:domain")))
                add("testImplementation", libs.findLibrary("junit").get())
                add("testImplementation", libs.findLibrary("mockk").get())
                add("testImplementation", libs.findLibrary("kotlinx-coroutines-test").get())
                add("testImplementation", libs.findLibrary("turbine").get())
                add("testImplementation", libs.findLibrary("kotest-assertions-core").get())
                // Compose Testing
                add("testImplementation", libs.findLibrary("androidx-compose-ui-test-junit4").get())
                add("debugImplementation", libs.findLibrary("androidx-compose-ui-test-manifest").get())
                add("debugImplementation", libs.findLibrary("androidx-activity-compose").get())
                // Roborazzi & Robolectric
                add("testImplementation", libs.findLibrary("robolectric").get())
                add("testImplementation", libs.findLibrary("roborazzi").get())
                add("testImplementation", libs.findLibrary("roborazzi-compose").get())
            }
        }
    }
}
