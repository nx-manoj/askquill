#include <jni.h>

// Supply a native library for the APK on 32-bit devices, where the dictionary
// remains available and the app marks local inference as unsupported.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_askquill_app_ai_NativeInference_generate(
    JNIEnv *, jobject, jbyteArray, jbyteArray, jbyteArray, jbyteArray, jint, jobject
) {
    return nullptr;
}
