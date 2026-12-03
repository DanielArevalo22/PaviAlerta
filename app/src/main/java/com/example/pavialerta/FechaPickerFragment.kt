
package com.example.pavialerta

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.DatePicker
import androidx.fragment.app.DialogFragment
import java.util.Calendar

interface FechaSeleccionadaListener {
    fun onFechaSeleccionada(dia: Int, mes: Int, anio: Int)
}

class FechaPickerFragment : DialogFragment(),
    DatePickerDialog.OnDateSetListener {

    override fun onCreateDialog(
        savedInstanceState: Bundle?
    ): DatePickerDialog {

        val calendar = Calendar.getInstance()

        return DatePickerDialog(
            requireContext(),
            this,
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }
    }

    override fun onDateSet(
        view: DatePicker,
        year: Int,
        month: Int,
        dayOfMonth: Int
    ) {
        (activity as? FechaSeleccionadaListener)
            ?.onFechaSeleccionada(
                dayOfMonth,
                month + 1,
                year
            )
    }
}
