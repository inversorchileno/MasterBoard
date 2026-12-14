# Start with shrinking only. Preserve names for stored tool settings and JNI.
-dontobfuscate

# PDFBox checks for this optional JPEG 2000 plug-in. Page images are
# rendered by android.graphics.pdf.PdfRenderer, not the PDFBox decoder.
-dontwarn com.gemalto.jp2.JP2Decoder
