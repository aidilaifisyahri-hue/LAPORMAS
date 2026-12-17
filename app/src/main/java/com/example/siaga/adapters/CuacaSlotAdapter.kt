package com.example.siaga.adapters

import android.content.Context
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.siaga.R
import com.example.siaga.models.PrakiraanSlot
import com.example.siaga.models.WeatherVisualType

object CuacaSlotAdapter {
    fun renderSlots(context: Context, container: LinearLayout, slots: List<PrakiraanSlot>) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(context)
        for (item in slots) {
            val card = inflater.inflate(R.layout.item_cuaca_slot, container, false)
            card.findViewById<TextView>(R.id.slotDayText).text = item.dayLabel
            card.findViewById<TextView>(R.id.slotHourText).text = item.hourLabel
            card.findViewById<TextView>(R.id.slotTempText).text = item.tempC?.let { "$it\u00B0C" } ?: "-"
            card.findViewById<TextView>(R.id.slotDescText).text = item.weatherDesc
            val slotIcon = when (item.visualType()) {
                WeatherVisualType.SUN -> R.drawable.ic_weather_sun
                WeatherVisualType.RAIN -> R.drawable.ic_weather_rain
                WeatherVisualType.CLOUD -> R.drawable.ic_weather_cloud
            }
            card.findViewById<ImageView>(R.id.slotWeatherIcon).setImageResource(slotIcon)
            container.addView(card)
        }
    }
}
