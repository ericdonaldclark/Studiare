package net.ericclark.studiare.components

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStorageUtilsTest {

    @Test
    fun mimeTypeForExtension_detectsAudioImageAndVideoTypes() {
        assertEquals("audio/mpeg", MediaStorageUtils.mimeTypeForExtension("Aguascalientes (1).mp3"))
        assertEquals("audio/mpeg", MediaStorageUtils.mimeTypeForExtension("VOICE.MP3"))
        assertEquals("audio/mp4", MediaStorageUtils.mimeTypeForExtension("clip.m4a"))
        assertEquals("audio/ogg", MediaStorageUtils.mimeTypeForExtension("sound.ogg"))
        assertEquals("audio/wav", MediaStorageUtils.mimeTypeForExtension("sample.wav"))
        assertEquals("image/png", MediaStorageUtils.mimeTypeForExtension("974px-Aguascalientes_en_México.svg (1).png"))
        assertEquals("image/jpeg", MediaStorageUtils.mimeTypeForExtension("photo.JPG"))
        assertEquals("image/webp", MediaStorageUtils.mimeTypeForExtension("diagram.webp"))
        assertEquals("image/svg+xml", MediaStorageUtils.mimeTypeForExtension("flag.svg"))
        assertEquals("video/mp4", MediaStorageUtils.mimeTypeForExtension("lesson.mp4"))
        assertEquals("video/webm", MediaStorageUtils.mimeTypeForExtension("clip.webm"))
    }

    @Test
    fun mimeTypeForExtension_fallsBackForUnknownOrMissingExtension() {
        assertEquals("application/octet-stream", MediaStorageUtils.mimeTypeForExtension("no_extension"))
        assertEquals("application/octet-stream", MediaStorageUtils.mimeTypeForExtension("archive.unknownext"))
    }
}
