package com.example.godpadzenosama;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PersonajeDB {

    private final int registro;
    private final String nombre;
    private final List<String> series;

    public PersonajeDB(int registro, String nombre, List<String> series) {
        this.registro = registro;
        this.nombre = nombre;
        this.series = Collections.unmodifiableList(new ArrayList<>(series));
    }

    public static PersonajeDB marcador(String texto) {
        return new PersonajeDB(0, texto, Collections.emptyList());
    }

    public boolean esMarcador() {
        return registro == 0;
    }

    public int getRegistro() {
        return registro;
    }

    public String getNombre() {
        return nombre;
    }

    public List<String> getSeries() {
        return series;
    }

    public String getRegistroFormateado() {
        return String.format(Locale.ROOT, "#%04d", registro);
    }

    @Override
    public String toString() {
        return nombre;
    }
}