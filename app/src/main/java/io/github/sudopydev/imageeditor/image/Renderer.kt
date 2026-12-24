package io.github.sudopydev.imageeditor.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import io.github.sudopydev.imageeditor.edit.Background
import io.github.sudopydev.imageeditor.edit.CropBox
import io.github.sudopydev.imageeditor.edit.Cutout
import io.github.sudopydev.imageeditor.edit.Edit
import io.github.sudopydev.imageeditor.edit.Frame
import io.github.sudopydev.imageeditor.edit.MaskStroke
import io.github.sudopydev.imageeditor.edit.PhotoFilter
import io.github.sudopydev.imageeditor.edit.PixelSize
import io.github.sudopydev.imageeditor.edit.Retouch
import io.github.sudopydev.imageeditor.edit.RetouchTool
import io.github.sudopydev.imageeditor.edit.Tone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Turns the photo and an [Edit] into a picture: retouch, cutout, geometry, color, then layers and frame on top.
 * It keeps the slow steps, so moving a slider only runs the fast ones.
 */
class Renderer(
    private val small: Bitmap,
    private val finder: PersonFinder,
    private val photo: (String) -> Bitmap?,
    private val worker: CoroutineDispatcher = Dispatchers.Default
) {
    private class Step(val retouch: List<Retouch>, val patch: Patch?)
    private class Retouched(val steps: List<Step>, val picture: Bitmap)
    private class KeptMask(val retouch: List<Retouch>, val strokes: List<MaskStroke>, val mask: Mask)
    private class Kept(val edit: Edit, val whole: Boolean, val picture: Bitmap)
    private class Cut(val retouch: List<Retouch>, val cutout: Cutout, val picture: Bitmap)

    private val lock = Mutex()
    private var retouched = Retouched(emptyList(), small) // why: a cache, changed only inside the lock
    private var found: Pair<List<Retouch>, FloatArray>? = null // why: a cache, changed only inside the lock
    private var kept: KeptMask? = null // why: a cache, changed only inside the lock
    private var cut: Cut? = null // why: a cache, changed only inside the lock
    private var base: Kept? = null // why: a cache, changed only inside the lock
    private var shown: Kept? = null // why: a cache, changed only inside the lock

    val size = PixelSize(small.width, small.height)

    /** The preview without layers and frame. With [whole], what the crop cuts away is shown too. */
    suspend fun preview(edit: Edit, whole: Boolean = false): Bitmap = withContext(worker) {
        lock.withLock {
            val wanted = edit.copy(layers = emptyList(), frame = Frame())
            val now = shown?.takeIf { it.edit == wanted && it.whole == whole }
                ?: Kept(wanted, whole, ColorEngine(edit.copy(tones = edit.tones - SLOW)).apply(base(edit, whole)))
            shown = now
            now.picture
        }
    }

    /** The slow half of the preview, before the colors. */
    private suspend fun base(edit: Edit, whole: Boolean): Bitmap {
        val slow = Edit(edit.geometry, edit.tones.filterKeys { it in SLOW }, retouch = edit.retouch, cutout = edit.cutout)
        base?.let { if (it.edit == slow && it.whole == whole) return it.picture }
        val geometry = if (whole) edit.geometry.copy(crop = CropBox()) else edit.geometry
        val picture = ColorEngine(Edit(tones = slow.tones)).apply(shaped(cutout(edit), edit.copy(geometry = geometry)))
        base = Kept(slow, whole, picture)
        return picture
    }

    /** Is there a person, or something the user painted? */
    suspend fun hasSubject(edit: Edit): Boolean = withContext(worker) { lock.withLock { !mask(edit).isEmpty } }

    /** The photo as it is now in every filter, small. */
    suspend fun filterPictures(edit: Edit): Map<PhotoFilter, Bitmap> = withContext(worker) {
        val plain = lock.withLock { shaped(cutout(edit), edit) }
        val size = PixelSize(plain.width, plain.height).fitted(FILTER_PICTURE)
        val tiny = plain.shrunk(size.width, size.height)
        PhotoFilter.entries.associateWith { ColorEngine(edit.copy(filter = it, filterStrength = 100)).apply(tiny) }
    }

    suspend fun thumbnail(edit: Edit): Bitmap {
        val picture = preview(edit)
        return withContext(worker) {
            val whole = PixelSize(picture.width, picture.height)
            val size = whole.fitted(minOf(THUMBNAIL_LONGEST, THUMBNAIL * whole.longer / whole.shorter))
            picture.shrunk(size.width, size.height).editableCopy().also { finish(it, edit) }
        }
    }

    private fun finish(picture: Bitmap, edit: Edit) {
        val canvas = Canvas(picture)
        LayerPainter(photo).draw(canvas, edit.layers, picture.width.toFloat(), picture.height.toFloat())
        drawFrame(canvas, edit.frame, picture.width.toFloat(), picture.height.toFloat())
    }

    /** The finished picture. [full] is the big photo, and it is changed. */
    suspend fun export(full: Bitmap, edit: Edit, longest: Int?): Bitmap = withContext(worker) {
        lock.withLock {
            retouch(edit.retouch)
            retouched.steps.zip(edit.retouch).forEach { (step, retouch) -> paintRetouch(full, retouch, step.patch) }
            val cut = if (edit.cutout.background == Background.ORIGINAL) {
                full
            } else {
                paintCutout(full, mask(edit), edit.cutout, edit.cutout.photo?.let(photo))
            }
            val shaped = shaped(cut, edit)
            val wanted = PixelSize(shaped.width, shaped.height).let { if (longest == null) it else it.fitted(longest) }
            val colored = ColorEngine(edit).apply(shaped.shrunk(wanted.width, wanted.height))
            val out = if (colored.isMutable && colored !== small) colored else colored.editableCopy()
            out.also { finish(it, edit) }
        }
    }

    private suspend fun retouch(wanted: List<Retouch>): Bitmap {
        val done = retouched.steps.lastOrNull()?.retouch.orEmpty()
        if (done == wanted) return retouched.picture
        val goesOn = wanted.size > done.size && wanted.subList(0, done.size) == done
        val start = if (goesOn) retouched else Retouched(emptyList(), small)
        val picture = start.picture.editableCopy()
        val steps = start.steps.toMutableList()
        for (count in start.steps.size + 1..wanted.size) {
            val now = wanted[count - 1]
            val patch = when (now.tool) {
                RetouchTool.BLUR, RetouchTool.PIXELATE -> null
                else -> planPatch(picture, now)
            }
            paintRetouch(picture, now, patch)
            steps += Step(wanted.subList(0, count), patch)
        }
        retouched = Retouched(steps, picture)
        return picture
    }

    private suspend fun mask(edit: Edit): Mask {
        kept?.let { if (it.retouch == edit.retouch && it.strokes == edit.cutout.strokes) return it.mask }
        val picture = retouch(edit.retouch)
        val person = found?.takeIf { it.first == edit.retouch }?.second ?: finder.find(picture)
        found = edit.retouch to person
        return buildMask(picture, person, edit.cutout.strokes).also { kept = KeptMask(edit.retouch, edit.cutout.strokes, it) }
    }

    private suspend fun cutout(edit: Edit): Bitmap {
        if (edit.cutout.background == Background.ORIGINAL) return retouch(edit.retouch)
        cut?.let { if (it.retouch == edit.retouch && it.cutout == edit.cutout) return it.picture }
        val mask = mask(edit)
        return paintCutout(retouch(edit.retouch), mask, edit.cutout, edit.cutout.photo?.let(photo))
            .also { cut = Cut(edit.retouch, edit.cutout, it) }
    }

    private fun shaped(picture: Bitmap, edit: Edit): Bitmap {
        val source = PixelSize(picture.width, picture.height)
        val matrix: Matrix = edit.geometry.matrix(source)
        if (matrix.isIdentity && edit.geometry.outputSize(source) == source) return picture
        val size = edit.geometry.outputSize(source)
        val out = createBitmap(size.width, size.height)
        Canvas(out).drawBitmap(picture, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private companion object {
        const val FILTER_PICTURE = 220

        /** Sharp in a square card, also when the photo is wide. */
        const val THUMBNAIL = 480
        const val THUMBNAIL_LONGEST = 960

        /** These look at many pixels around each pixel. */
        val SLOW = setOf(Tone.NOISE, Tone.SHARPNESS)
    }
}
