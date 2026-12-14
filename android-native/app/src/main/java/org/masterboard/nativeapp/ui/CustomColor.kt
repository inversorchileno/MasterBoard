package org.masterboard.nativeapp.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Colorize

val LocalCanvas = compositionLocalOf<GpuBoardView?> { null }

@Composable
fun CustomColor(initial:Int,onSelect:(Int)->Unit) {
    ColorActions(initial,onSelect) { wheel, picker -> Row { wheel(28); picker(30) } }
}

@Composable
internal fun ColorActions(initial:Int, onSelect:(Int)->Unit,
    content:@Composable (@Composable (Int)->Unit, @Composable (Int)->Unit)->Unit
) {
    val canvas=LocalCanvas.current
    var open by remember { mutableStateOf(false) }
    var sample by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    content({ diameter ->
        Box(Modifier.size(diameter.dp).background(Brush.sweepGradient((0..6).map { Color.hsv(it*60f,1f,1f) }),CircleShape)
            .clickable(onClickLabel="Color personalizado") { open=true }
            .padding((diameter/5).dp).background(Color(initial),CircleShape))
    }, { diameter ->
        Icon(Icons.Default.Colorize,"Cuentagotas",Modifier.size(diameter.dp)
            .clickable { sample=canvas?.captureVisibleBitmap() }.padding(1.dp))
    })
    sample?.let { bmp ->
        androidx.compose.ui.window.Dialog(onDismissRequest={sample=null},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
            Image(bmp.asImageBitmap(),"Toca el color del lienzo",Modifier.fillMaxSize().pointerInput(bmp) {
                detectTapGestures { pos ->
                    onSelect(bmp.getPixel((pos.x*bmp.width/size.width).toInt().coerceIn(0,bmp.width-1),
                        (pos.y*bmp.height/size.height).toInt().coerceIn(0,bmp.height-1)))
                    sample=null
                }
            },contentScale=ContentScale.FillBounds)
        }
    }
    if(open) {
        val hsv=remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial,it) } }
        var h by remember { mutableFloatStateOf(hsv[0]) }
        var s by remember { mutableFloatStateOf(hsv[1]) }
        var v by remember { mutableFloatStateOf(hsv[2]) }
        val chosen=Color.hsv(h,s,v)
        AlertDialog(onDismissRequest={open=false},title={Text("Color personalizado")},text={
            Column {
                Box(Modifier.fillMaxWidth().height(50.dp).background(chosen))
                Text("Tono")
                Slider(h,{h=it},valueRange=0f..360f)
                Text("Saturación")
                Slider(s,{s=it})
                Text("Brillo")
                Slider(v,{v=it})
            }
        },confirmButton={TextButton(onClick={onSelect(chosen.toArgb());open=false}){Text("Aplicar")}},
        dismissButton={TextButton(onClick={open=false}){Text("Cancelar")}})
    }
}
