package org.masterboard.nativeapp.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// A monospaced table remains readable as ordinary text in an exported document.
internal fun tableRows(text:String): List<List<String>> {
    if (!text.startsWith("┌") || !text.endsWith("┘")) return emptyList()
    return text.lines().filter { it.startsWith("│") && it.endsWith("│") }.map { line ->
        line.drop(1).dropLast(1).split("│").map { it.trim() }
    }
}

internal fun tableText(rows:List<List<String>>):String {
    val widths=rows.first().indices.map { c -> rows.maxOf { it[c].length }.coerceAtLeast(4) }
    fun rule(left:String,join:String,right:String)=widths.joinToString(join,left,right) { "─".repeat(it+2) }
    return rows.joinToString("\n"+rule("├","┼","┤")+"\n",rule("┌","┬","┐")+"\n","\n"+rule("└","┴","┘")) { row ->
        row.indices.joinToString("│","│","│") { " "+row[it].padEnd(widths[it])+" " }
    }
}

@Composable
internal fun TableEditor(initial:String,close:()->Unit,save:(String)->Unit) {
    val old=remember { tableRows(initial) }
    var rows by remember { mutableIntStateOf(old.size.takeIf { it>0 } ?: 3) }
    var cols by remember { mutableIntStateOf(old.firstOrNull()?.size ?: 3) }
    val cells=remember { mutableStateMapOf<Pair<Int,Int>,String>() }
    fun cell(i:Int,j:Int)=cells[i to j] ?: old.getOrNull(i)?.getOrNull(j).orEmpty()
    AlertDialog(onDismissRequest=close,title={Text("Tabla")},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Filas: $rows")
            Slider(rows.toFloat(),{rows=it.toInt()},valueRange=1f..12f,steps=10)
            Text("Columnas: $cols")
            Slider(cols.toFloat(),{cols=it.toInt()},valueRange=1f..8f,steps=6)
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                repeat(rows) { i -> Row {
                    repeat(cols) { j ->
                        OutlinedTextField(cell(i,j),{cells[i to j]=it.replace("│","|")},singleLine=true,modifier=Modifier.width(115.dp))
                    }
                } }
            }
        }
    },confirmButton={TextButton(onClick={ save(tableText(List(rows){ i -> List(cols){ j -> cell(i,j) } })) }){Text("Guardar")}},
        dismissButton={TextButton(onClick=close){Text("Cancelar")}})
}
