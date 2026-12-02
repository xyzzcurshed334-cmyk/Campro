package com.example.camerapro.live

import android.media.ExifInterface
import java.io.File

object MotionPhotoMuxer {
    private const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000"
    
    private val MOTION_XMP_TEMPLATE = """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        GCamera:MotionPhoto="1"
        GCamera:MotionPhotoVersion="1"
        GCamera:MotionPhotoPresentationTimestampUs="0">
      <Container:Directory xmlns:Container="http://ns.google.com/photos/1.0/container/">
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary"
                xmlns:Item="http://ns.google.com/photos/1.0/container/item/"/>
          </rdf:li>
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto"
                Item:Length="%1${'$'}d" Item:Padding="0"
                xmlns:Item="http://ns.google.com/photos/1.0/container/item/"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
""".trimIndent()

    fun merge(jpg: File, mp4: File, output: File): Boolean {
        return try {
            val jpgBytes = jpg.readBytes()
            val mp4Bytes = mp4.readBytes()
            val xmp = MOTION_XMP_TEMPLATE.format(mp4Bytes.size).toByteArray()

            val outStream = output.outputStream()
            outStream.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte())) 
            outStream.write(0xFF); outStream.write(0xE1)
            val segLen = 2 + XMP_HEADER.toByteArray().size + xmp.size
            outStream.write((segLen shr 8) and 0xFF)
            outStream.write(segLen and 0xFF)
            outStream.write(XMP_HEADER.toByteArray())
            outStream.write(xmp)
            outStream.write(jpgBytes, 2, jpgBytes.size - 2)
            outStream.write(mp4Bytes)
            outStream.flush()
            outStream.close()

            try {
                val exif = ExifInterface(output.absolutePath)
                exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "MotionPhoto_Data")
                exif.saveAttributes()
            } catch (e: Exception) { e.printStackTrace() }
            true
        } catch (e: Exception) { e.printStackTrace(); false }
    }
}
