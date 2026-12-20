# Qingwen AI keeps its runtime JSON models via kotlinx.serialization's generated
# serializers. The library ships its own consumer rules.

# OkHttp ships its own consumer rules. Do not enable OkHttp's debug logging in
# this app: request headers contain the user's API key.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
# PDFBox-Android optionally references Gemalto JPEG2000 decoding; the app
# handles standard PDFs and does not need this optional decoder.
-dontwarn com.gemalto.jp2.**
