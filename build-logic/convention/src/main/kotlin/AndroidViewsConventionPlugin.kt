import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.findByType

class AndroidViewsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            extensions.findByType<ApplicationExtension>()?.apply {
                buildFeatures.viewBinding = true
            }
            extensions.findByType<LibraryExtension>()?.apply {
                buildFeatures.viewBinding = true
            }

            dependencies {
                add("implementation", libs.findLibrary("androidx-appcompat").get())
                add("implementation", libs.findLibrary("androidx-activity-ktx").get())
                add("implementation", libs.findLibrary("androidx-fragment-ktx").get())
                add("implementation", libs.findLibrary("androidx-constraintlayout").get())
                add("implementation", libs.findLibrary("androidx-recyclerview").get())
                add("implementation", libs.findLibrary("androidx-coordinatorlayout").get())
                add("implementation", libs.findLibrary("google-material").get())
                add("implementation", libs.findLibrary("androidx-lifecycle-runtime-ktx").get())
                add("implementation", libs.findLibrary("androidx-lifecycle-viewmodel-ktx").get())
            }
        }
    }
}
