package com.example.godpadzenosama;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.R.attr;
import com.google.android.material.color.MaterialColors;

import java.util.List;

public class PersonajeSpinnerAdapter extends ArrayAdapter<PersonajeDB> {

    private final LayoutInflater inflador;

    public PersonajeSpinnerAdapter(@NonNull Context contexto,
                                   @NonNull List<PersonajeDB> personajes) {
        super(contexto, R.layout.item_spinner_seleccion, personajes);
        inflador = LayoutInflater.from(contexto);
    }

    @NonNull
    @Override
    public View getView(int posicion, View vistaReciclada, @NonNull ViewGroup padre) {
        TextView texto = (TextView) (vistaReciclada != null
                ? vistaReciclada
                : inflador.inflate(R.layout.item_spinner_seleccion, padre, false));

        PersonajeDB personaje = getItem(posicion);
        if (personaje == null || personaje.esMarcador()) {
            texto.setText(personaje != null ? personaje.getNombre() : "");
            int rol = MaterialColors.getColor(texto, attr.colorOnSurfaceVariant);
            texto.setTextColor(rol);
        } else {
            texto.setText(getContext().getString(R.string.formato_seleccion,
                    personaje.getRegistroFormateado(), personaje.getNombre()));
            texto.setTextColor(MaterialColors.getColor(texto, attr.colorOnSurface));
        }
        return texto;
    }

    @Override
    public View getDropDownView(int posicion, View vistaReciclada,
                                @NonNull ViewGroup padre) {
        View fila = vistaReciclada;
        FilaHolder holder;
        if (fila == null) {
            fila = inflador.inflate(R.layout.item_spinner_lista, padre, false);
            holder = new FilaHolder(fila);
            fila.setTag(holder);
        } else {
            holder = (FilaHolder) fila.getTag();
        }

        PersonajeDB personaje = getItem(posicion);
        if (personaje == null || personaje.esMarcador()) {
            holder.numero.setText("");
            holder.nombre.setText(personaje != null ? personaje.getNombre() : "");
            holder.series.setVisibility(View.GONE);
        } else {
            holder.numero.setText(personaje.getRegistroFormateado());
            holder.nombre.setText(personaje.getNombre());
            holder.series.setText(String.join(" · ", personaje.getSeries()));
            holder.series.setVisibility(View.VISIBLE);
        }
        fila.setEnabled(isEnabled(posicion));
        return fila;
    }

    @Override
    public boolean isEnabled(int posicion) {
        return posicion != 0;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    private static class FilaHolder {
        final TextView numero;
        final TextView nombre;
        final TextView series;

        FilaHolder(View fila) {
            numero = fila.findViewById(R.id.textoNumeroFila);
            nombre = fila.findViewById(R.id.textoNombreFila);
            series = fila.findViewById(R.id.textoTiposFila);
        }
    }
}