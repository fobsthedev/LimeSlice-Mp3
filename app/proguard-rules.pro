# Keep the core library classes and all their members
-keep class com.yausername.youtubedl_android.** { *; }

# If using the ffmpeg or aria2 extensions, keep those as well
-keep class com.yausername.ffmpeg.** { *; }
-keep class com.yausername.aria2c.** { *; }

# Keep the models that are populated via reflection/JSON mapping
-keep class com.yausername.youtubedl_android.mapper.** { *; }
-keep class com.yausername.youtubedl_android.model.** { *; }

# If your project uses Apache Commons Compress
-keep class org.apache.commons.compress.archivers.zip.** { *; }
