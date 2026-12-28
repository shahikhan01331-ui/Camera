# Venice Camera

## বিল্ড
    echo "sdk.dir=$ANDROID_HOME" > local.properties
    ./gradlew assembleDebug

## মডেল (নিজে যোগ করো)
- app/src/main/assets/models/depth.tflite  — Depth Anything V2 small, INT8, input 1x256x256x3 float
- app/src/main/assets/models/matte.tflite  — P1

## ক্রম
1. CameraCapabilities.scan() চালিয়ে ফোনের সামর্থ্য দেখো
2. ম্যাটিং মডেল বসাও (এখন কেন্দ্র-বৃত্ত স্টাব)
3. ফেস ডিটেকশন যোগ করে ProtectionMask-এ পাস করো
4. লাইভ প্রিভিউ বোকেহ (SurfaceTexture পাইপলাইন)
