package com.lanteam.bookbox.tsp

import android.view.ViewGroup
import android.widget.CheckBox
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToLong

private class LockerAdapter(
    private val lockers: List<Locker>,
    private val textColor: Int,
    private val onToggle: (Int) -> Unit
) : RecyclerView.Adapter<LockerAdapter.Holder>() {
    var selected: Set<Int> = emptySet()

    class Holder(val box: CheckBox) : RecyclerView.ViewHolder(box)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val box = CheckBox(parent.context)
        box.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        box.setTextColor(textColor)
        return Holder(box)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val locker = lockers[position]
        holder.box.text = "${locker.city}, ${locker.address}"
        holder.box.isChecked = locker.id in selected
        holder.box.setOnClickListener { onToggle(locker.id) }
    }

    override fun getItemCount() = lockers.size
}

@Composable
fun RouteSetupScreen(vm: RouteViewModel, onShowResult: () -> Unit) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()

    LaunchedEffect(vm.finished) {
        if (vm.finished) {
            vm.finished = false
            onShowResult()
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Optimize")
                FilterChip(!vm.optimizeTime, { vm.optimizeTime = false }, { Text("Distance") })
                FilterChip(vm.optimizeTime, { vm.optimizeTime = true }, { Text("Time") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Population", vm.population, Modifier.weight(1f)) { vm.population = it }
                NumberField("Evaluations", vm.evaluations, Modifier.weight(1f)) { vm.evaluations = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Crossover", vm.crossover, Modifier.weight(1f)) { vm.crossover = it }
                NumberField("Mutation", vm.mutation, Modifier.weight(1f)) { vm.mutation = it }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${vm.selected.size} of ${vm.lockers.size} selected", Modifier.weight(1f))
                TextButton({ vm.selected = vm.lockers.map { it.id }.toSet() }) { Text("All") }
                TextButton({ vm.selected = emptySet() }) { Text("None") }
            }

            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { context ->
                    RecyclerView(context).apply {
                        layoutManager = LinearLayoutManager(context)
                        adapter = LockerAdapter(vm.lockers, textColor, vm::toggle)
                    }
                },
                update = { view ->
                    val adapter = view.adapter as LockerAdapter
                    val selected = vm.selected
                    if (adapter.selected != selected) {
                        adapter.selected = selected
                        adapter.notifyDataSetChanged()
                    }
                }
            )

            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (vm.running) {
                LinearProgressIndicator(
                    progress = { vm.progress },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                OutlinedButton(vm::cancel, Modifier.fillMaxWidth()) { Text("Cancel search") }
            } else {
                Button(vm::start, Modifier.fillMaxWidth()) { Text("Find route") }
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}