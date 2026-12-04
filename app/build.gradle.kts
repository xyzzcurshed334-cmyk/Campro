kotlinOptions {
    jvmTarget = "17"
    freeCompilerArgs += "-opt-in=androidx.camera.core.ExperimentalGetImage"
    freeCompilerArgs += "-opt-in=androidx.camera.video.ExperimentalVideo"
}
