# Sensitive previews

Settings → Privacy → Blur sensitive previews. It is off by default.

1. Download the original `320n.onnx` from the [NudeNet v3.4 weights release](https://github.com/notAI-tech/NudeNet/releases/tag/v3.4-weights).
2. In Raya, choose **Import detector**, select the file, and enable the switch. Raya checks the original file hash and the model's tensor shape.
3. Gallery thumbnails, photo viewer, and slideshow cover detections while this is enabled. The viewer asks before playing video or supported animated images.

Images and sampled video frames are evaluated locally. Raya does not upload media, install the model for you, or modify the source file. Sampled video is not a frame-by-frame check. The model can miss or misclassify content, and this feature is not a lock; use Vault for files that must stay private. Editor, sharing and external apps are intentional actions and are not protected display surfaces.

Model weights are not included in the APK. See [NudeNet](https://github.com/notAI-tech/NudeNet) for the upstream project and terms.
