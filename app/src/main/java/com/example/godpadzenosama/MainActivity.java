package com.example.godpadzenosama;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity
        implements AdapterView.OnItemSelectedListener {

    private static final String TAG = "GodPadZeno";

    private View raiz;
    private MaterialToolbar barraSuperior;
    private TextInputLayout campoBusqueda;
    private TextInputEditText textoBusqueda;
    private Button botonBuscar;
    private ChipGroup grupoFiltroSaga;
    private Spinner spinnerPersonajes;
    private Button botonVerFicha;
    private LinearProgressIndicator indicadorCarga;
    private TextView textoEstado;
    private Button botonReintentar;

    private final List<PersonajeDB> todosLosPersonajes = new ArrayList<>();
    private final List<PersonajeDB> registrosGodPad = new ArrayList<>();
    private PersonajeSpinnerAdapter adaptador;
    private DragonBallWikiCliente wikiCliente;

    private PopupWindow fichaFlotante;
    private int solicitudActual = 0;
    private String sagaActiva = null;
    private boolean usarCacheDetalle = true;

    private String ultimaConsulta = "";
    private int indiceCoincidencia = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        wikiCliente = new DragonBallWikiCliente(this);
        enlazarVistas();

        int separacionLista =
                getResources().getDimensionPixelSize(R.dimen.separacion_lista_spinner);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            int tipos = WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime();
            Insets barras = insets.getInsets(tipos);
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);

            int barraNavegacion =
                    insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            spinnerPersonajes.setDropDownVerticalOffset(separacionLista + barraNavegacion);
            return insets;
        });

        configurarBarraSuperior();
        configurarBuscador();
        configurarFiltrosSaga();
        configurarSpinner();
        configurarCarga();
        cargarPersonajes(false);
    }

    @Override
    protected void onDestroy() {
        cerrarFicha();
        wikiCliente.cerrar();
        super.onDestroy();
    }

    private void enlazarVistas() {
        raiz = findViewById(R.id.main);
        barraSuperior = findViewById(R.id.barraSuperior);
        campoBusqueda = findViewById(R.id.campoBusqueda);
        textoBusqueda = findViewById(R.id.textoBusqueda);
        botonBuscar = findViewById(R.id.botonBuscar);
        grupoFiltroSaga = findViewById(R.id.grupoFiltroSaga);
        spinnerPersonajes = findViewById(R.id.spinnerPokemon);
        botonVerFicha = findViewById(R.id.botonVerFicha);
        indicadorCarga = findViewById(R.id.indicadorCarga);
        textoEstado = findViewById(R.id.textoEstado);
        botonReintentar = findViewById(R.id.botonReintentar);
    }

    private void configurarBarraSuperior() {
        barraSuperior.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.accion_recargar) {
                usarCacheDetalle = false;
                cargarPersonajes(true);
                return true;
            }
            return false;
        });
    }

    private void configurarBuscador() {
        botonBuscar.setOnClickListener(v -> buscarPersonaje());

        textoBusqueda.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                buscarPersonaje();
                return true;
            }
            return false;
        });

        textoBusqueda.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int a, int c) {
                campoBusqueda.setError(null);
                campoBusqueda.setHelperText(getString(R.string.ayuda_busqueda));
                ultimaConsulta = "";
                indiceCoincidencia = -1;
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void configurarFiltrosSaga() {
        grupoFiltroSaga.setOnCheckedStateChangeListener((grupo, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipDB) {
                sagaActiva = "Dragon Ball";
            } else if (id == R.id.chipDBZ) {
                sagaActiva = "Dragon Ball Z";
            } else if (id == R.id.chipDBGT) {
                sagaActiva = "Dragon Ball GT";
            } else if (id == R.id.chipDBSuper) {
                sagaActiva = "Dragon Ball Super";
            } else {
                sagaActiva = null;
            }
            ultimaConsulta = "";
            indiceCoincidencia = -1;
            aplicarFiltroSaga();
        });
    }

    private void aplicarFiltroSaga() {
        PersonajeDB marcador = registrosGodPad.get(0);
        registrosGodPad.clear();
        registrosGodPad.add(marcador);

        for (PersonajeDB p : todosLosPersonajes) {
            if (sagaActiva == null || p.getSeries().contains(sagaActiva)) {
                registrosGodPad.add(p);
            }
        }
        adaptador.notifyDataSetChanged();
        spinnerPersonajes.setSelection(0);

        int visibles = registrosGodPad.size() - 1;
        if (!todosLosPersonajes.isEmpty()) {
            if (sagaActiva == null) {
                textoEstado.setText(getString(R.string.estado_listo, visibles));
            } else {
                textoEstado.setText(getString(R.string.estado_filtro, visibles, sagaActiva));
            }
            barraSuperior.setSubtitle(getResources().getQuantityString(
                    R.plurals.subtitulo_total, visibles, visibles));
        }
    }

    private void buscarPersonaje() {
        Editable editable = textoBusqueda.getText();
        String escrito = editable != null ? editable.toString().trim() : "";
        String consulta = normalizar(escrito);
        if (consulta.isEmpty()) {
            campoBusqueda.setError(getString(R.string.error_busqueda_vacia));
            return;
        }

        List<Integer> coincidencias = new ArrayList<>();
        for (int i = 1; i < registrosGodPad.size(); i++) {
            if (coincide(registrosGodPad.get(i), consulta)) {
                coincidencias.add(i);
            }
        }
        if (coincidencias.isEmpty()) {
            campoBusqueda.setError(
                    getString(R.string.error_sin_coincidencias, escrito));
            return;
        }

        if (!consulta.matches("\\d+")) {
            coincidencias.sort(Comparator
                    .comparingInt((Integer idx) ->
                            nivelRelevancia(registrosGodPad.get(idx).getNombre(), consulta))
                    .thenComparingInt(idx ->
                            normalizar(registrosGodPad.get(idx).getNombre()).length()));
        }

        if (consulta.equals(ultimaConsulta)) {
            indiceCoincidencia = (indiceCoincidencia + 1) % coincidencias.size();
        } else {
            ultimaConsulta = consulta;
            indiceCoincidencia = 0;
        }

        campoBusqueda.setError(null);
        campoBusqueda.setHelperText(getString(R.string.ayuda_coincidencia,
                indiceCoincidencia + 1, coincidencias.size()));
        ocultarTeclado();
        seleccionarYMostrar(coincidencias.get(indiceCoincidencia));
    }

    private static int nivelRelevancia(String nombreOriginal, String consultaNorm) {
        String norm = normalizar(nombreOriginal);
        if (norm.equals(consultaNorm)) {
            return 0;
        }
        if (norm.startsWith(consultaNorm)) {
            return 1;
        }
        return 2;
    }

    private static boolean coincide(PersonajeDB personaje, String consulta) {
        if (consulta.matches("\\d+")) {
            String sinCeros = consulta.replaceFirst("^0+(?!$)", "");
            return String.valueOf(personaje.getRegistro()).equals(sinCeros);
        }
        return normalizar(personaje.getNombre()).contains(consulta);
    }

    private void configurarSpinner() {
        registrosGodPad.add(PersonajeDB.marcador(getString(R.string.spinner_marcador)));
        adaptador = new PersonajeSpinnerAdapter(this, registrosGodPad);
        spinnerPersonajes.setAdapter(adaptador);
        spinnerPersonajes.setOnItemSelectedListener(this);

        botonVerFicha.setOnClickListener(v -> {
            PersonajeDB elegido = (PersonajeDB) spinnerPersonajes.getSelectedItem();
            if (elegido != null && !elegido.esMarcador()) {
                mostrarFicha(elegido);
            }
        });
    }

    @Override
    public void onItemSelected(AdapterView<?> padre, View vista,
                               int posicion, long id) {
        PersonajeDB personaje = adaptador.getItem(posicion);
        boolean esGuerrero = personaje != null && !personaje.esMarcador();
        botonVerFicha.setEnabled(esGuerrero);
        if (esGuerrero) {
            mostrarFicha(personaje);
        }
    }

    @Override
    public void onNothingSelected(AdapterView<?> padre) {
        botonVerFicha.setEnabled(false);
    }

    private void seleccionarYMostrar(int posicion) {
        if (spinnerPersonajes.getSelectedItemPosition() == posicion) {
            mostrarFicha(registrosGodPad.get(posicion));
        } else {
            spinnerPersonajes.setSelection(posicion);
        }
    }

    private void configurarCarga() {
        botonReintentar.setOnClickListener(v -> cargarPersonajes(true));
    }

    private void cargarPersonajes(boolean forzarRed) {
        cerrarFicha();
        if (forzarRed && !hayConexion()) {
            mostrarError(getString(R.string.error_sin_conexion));
            return;
        }
        indicadorCarga.show();
        textoEstado.setText(R.string.estado_cargando);
        botonReintentar.setVisibility(View.GONE);
        spinnerPersonajes.setEnabled(false);
        botonBuscar.setEnabled(false);

        wikiCliente.obtenerPersonajes(forzarRed,
                new DragonBallWikiCliente.Respuesta<DragonBallWikiCliente.ResultadoCarga<List<PersonajeDB>>>() {
                    @Override
                    public void exito(DragonBallWikiCliente.ResultadoCarga<List<PersonajeDB>> res) {
                        todosLosPersonajes.clear();
                        todosLosPersonajes.addAll(res.datos);
                        aplicarFiltroSaga();

                        spinnerPersonajes.setEnabled(true);
                        botonBuscar.setEnabled(true);
                        indicadorCarga.hide();

                        int total = todosLosPersonajes.size();
                        if (res.desdeCache && sagaActiva == null) {
                            textoEstado.setText(getString(R.string.estado_cache, total));
                        }
                    }

                    @Override
                    public void error(Exception causa) {
                        if (!hayConexion()) {
                            mostrarError(getString(R.string.error_sin_conexion));
                        } else {
                            mostrarError(getString(R.string.error_carga, causa.getMessage()));
                        }
                    }
                });
    }

    private void mostrarError(String mensaje) {
        indicadorCarga.hide();
        textoEstado.setText(mensaje);
        botonReintentar.setVisibility(View.VISIBLE);
    }

    private void mostrarFicha(PersonajeDB personaje) {
        cerrarFicha();

        View contenido = getLayoutInflater().inflate(R.layout.popup_pokemon, null);
        TextView textoNumero = contenido.findViewById(R.id.textoNumero);
        TextView textoNombre = contenido.findViewById(R.id.textoNombre);
        textoNumero.setText(personaje.getRegistroFormateado());
        textoNombre.setText(personaje.getNombre());

        ChipGroup grupoSeries = contenido.findViewById(R.id.grupoTipos);
        for (String serie : personaje.getSeries()) {
            Chip chip = new Chip(this);
            chip.setText(serie);
            chip.setClickable(false);
            grupoSeries.addView(chip);
        }

        int margen = getResources().getDimensionPixelSize(R.dimen.margen_ficha);
        int ancho = Math.min(
                getResources().getDisplayMetrics().widthPixels - 2 * margen,
                getResources().getDimensionPixelSize(R.dimen.ancho_maximo_ficha));

        PopupWindow ficha = new PopupWindow(contenido, ancho,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        ficha.setOutsideTouchable(true);
        ficha.setBackgroundDrawable(
                AppCompatResources.getDrawable(this, R.drawable.bg_ficha_flotante));
        ficha.setElevation(getResources().getDimension(R.dimen.elevacion_ficha));
        ficha.setAnimationStyle(android.R.style.Animation_Dialog);
        ficha.setOnDismissListener(() -> {
            if (fichaFlotante == ficha) {
                fichaFlotante = null;
                solicitudActual++;
            }
        });
        fichaFlotante = ficha;
        ficha.showAtLocation(raiz, Gravity.CENTER, 0, 0);

        cargarDescripcion(personaje, contenido);
    }

    private void cargarDescripcion(PersonajeDB personaje, View contenido) {
        final int solicitud = ++solicitudActual;
        LinearProgressIndicator progreso = contenido.findViewById(R.id.progresoDetalle);
        TextView descripcion = contenido.findViewById(R.id.textoDescripcion);
        TextView origenDatos = contenido.findViewById(R.id.textoOrigenDatos);
        ImageView imagen = contenido.findViewById(R.id.imagenPokemon);
        Button botonWiki = contenido.findViewById(R.id.botonAbrirWikidex);

        wikiCliente.obtenerDetalle(personaje.getNombre(), !usarCacheDetalle,
                new DragonBallWikiCliente.Respuesta<DragonBallWikiCliente.ResultadoCarga<DetallePersonaje>>() {
                    @Override
                    public void exito(DragonBallWikiCliente.ResultadoCarga<DetallePersonaje> res) {
                        if (solicitud != solicitudActual) {
                            return;
                        }
                        DetallePersonaje detalle = res.datos;
                        progreso.setVisibility(View.GONE);
                        descripcion.setText(detalle.getDescripcion().isEmpty()
                                ? getString(R.string.ficha_sin_descripcion)
                                : detalle.getDescripcion());

                        origenDatos.setText(res.desdeCache
                                ? R.string.origen_cache
                                : R.string.origen_red);
                        origenDatos.setVisibility(View.VISIBLE);

                        configurarAcciones(botonWiki, detalle.getUrlPagina());
                        if (detalle.getUrlImagen() != null) {
                            cargarImagen(personaje, detalle.getUrlImagen(), imagen, solicitud);
                        }
                    }

                    @Override
                    public void error(Exception causa) {
                        if (solicitud == solicitudActual) {
                            progreso.setVisibility(View.GONE);
                            descripcion.setText(
                                    getString(R.string.ficha_error, causa.getMessage()));
                        }
                    }
                });
    }

    private void cargarImagen(PersonajeDB personaje, String url, ImageView imagen,
                              int solicitud) {
        wikiCliente.descargarImagen(url, new DragonBallWikiCliente.Respuesta<Bitmap>() {
            @Override
            public void exito(Bitmap bitmap) {
                if (solicitud == solicitudActual) {
                    imagen.setPadding(0, 0, 0, 0);
                    imagen.setImageBitmap(bitmap);
                }
            }

            @Override
            public void error(Exception causa) {
                Log.w(TAG, "Sin imagen para " + personaje.getNombre(), causa);
            }
        });
    }

    private void configurarAcciones(Button botonWiki, String urlPagina) {
        botonWiki.setEnabled(true);
        botonWiki.setOnClickListener(v -> {
            cerrarFicha();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlPagina)));
            } catch (ActivityNotFoundException sinNavegador) {
                Snackbar.make(raiz, R.string.error_sin_navegador,
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void cerrarFicha() {
        if (fichaFlotante != null) {
            fichaFlotante.dismiss();
        }
    }

    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private boolean hayConexion() {
        ConnectivityManager red = getSystemService(ConnectivityManager.class);
        NetworkCapabilities capacidades =
                red.getNetworkCapabilities(red.getActiveNetwork());
        return capacidades != null && capacidades.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void ocultarTeclado() {
        WindowCompat.getInsetsController(getWindow(), textoBusqueda)
                .hide(WindowInsetsCompat.Type.ime());
        textoBusqueda.clearFocus();
    }
}