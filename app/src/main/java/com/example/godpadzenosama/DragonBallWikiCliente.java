package com.example.godpadzenosama;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DragonBallWikiCliente {

    private static final String API = "https://dragonball.fandom.com/es/api.php";
    private static final String AGENTE =
            "GodPadZenoSama/1.1 (Android; practica escolar)";
    private static final int TIEMPO_ESPERA_MS = 15_000;

    private static final String PREFS_CACHE = "godpad_wiki_cache";
    private static final String CLAVE_LISTA = "lista_personajes_v1";
    private static final String PREFIJO_DETALLE = "detalle_v1_";

    private static final String[][] CATEGORIAS_SERIES = {
            {"Categoría:Personajes_de_Dragon_Ball", "Dragon Ball"},
            {"Categoría:Personajes_de_Dragon_Ball_Z", "Dragon Ball Z"},
            {"Categoría:Personajes_de_Dragon_Ball_GT", "Dragon Ball GT"},
            {"Categoría:Personajes_de_Dragon_Ball_Super", "Dragon Ball Super"}
    };

    public static class ResultadoCarga<T> {
        public final T datos;
        public final boolean desdeCache;

        public ResultadoCarga(T datos, boolean desdeCache) {
            this.datos = datos;
            this.desdeCache = desdeCache;
        }
    }

    public interface Respuesta<T> {
        void exito(T resultado);
        void error(Exception causa);
    }

    private interface Tarea<T> {
        T ejecutar() throws Exception;
    }

    private final SharedPreferences cache;
    private final ExecutorService hilos = Executors.newFixedThreadPool(2);
    private final Handler hiloPrincipal = new Handler(Looper.getMainLooper());

    public DragonBallWikiCliente(Context contexto) {
        this.cache = contexto.getApplicationContext()
                .getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE);
    }

    public void obtenerPersonajes(boolean forzarRed,
                                  Respuesta<ResultadoCarga<List<PersonajeDB>>> respuesta) {
        ejecutar(() -> {
            if (!forzarRed) {
                List<PersonajeDB> guardados = leerListaCache();
                if (!guardados.isEmpty()) {
                    return new ResultadoCarga<>(guardados, true);
                }
            }

            Collator ordenEspanol = Collator.getInstance(new Locale("es", "MX"));
            ordenEspanol.setStrength(Collator.PRIMARY);

            Map<String, List<String>> porNombre = new TreeMap<>(ordenEspanol);

            for (String[] par : CATEGORIAS_SERIES) {
                descargarCategoria(par[0], par[1], porNombre);
            }

            if (porNombre.isEmpty()) {
                throw new IOException("No se recibieron personajes desde Dragon Ball Wiki");
            }

            List<PersonajeDB> resultado = new ArrayList<>(porNombre.size());
            int indice = 1;
            for (Map.Entry<String, List<String>> entrada : porNombre.entrySet()) {
                resultado.add(new PersonajeDB(
                        indice++,
                        entrada.getKey(),
                        entrada.getValue()));
            }
            guardarListaCache(resultado);
            return new ResultadoCarga<>(resultado, false);
        }, respuesta);
    }

    private List<PersonajeDB> leerListaCache() {
        String raw = cache.getString(CLAVE_LISTA, null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            JSONArray arreglo = new JSONArray(raw);
            List<PersonajeDB> lista = new ArrayList<>(arreglo.length());
            for (int i = 0; i < arreglo.length(); i++) {
                JSONObject item = arreglo.getJSONObject(i);
                JSONArray arrSeries = item.getJSONArray("s");
                List<String> series = new ArrayList<>(arrSeries.length());
                for (int j = 0; j < arrSeries.length(); j++) {
                    series.add(arrSeries.getString(j));
                }
                lista.add(new PersonajeDB(item.getInt("r"), item.getString("n"), series));
            }
            return lista;
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private void guardarListaCache(List<PersonajeDB> lista) {
        try {
            JSONArray arreglo = new JSONArray();
            for (PersonajeDB p : lista) {
                JSONObject item = new JSONObject();
                item.put("r", p.getRegistro());
                item.put("n", p.getNombre());
                JSONArray arrSeries = new JSONArray();
                for (String s : p.getSeries()) {
                    arrSeries.put(s);
                }
                item.put("s", arrSeries);
                arreglo.put(item);
            }
            cache.edit().putString(CLAVE_LISTA, arreglo.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static void descargarCategoria(String categoria, String etiquetaSerie,
                                           Map<String, List<String>> destino) throws Exception {
        String continuar = null;
        int paginasLeidas = 0;

        do {
            StringBuilder url = new StringBuilder(API)
                    .append("?action=query&format=json&formatversion=2")
                    .append("&list=categorymembers")
                    .append("&cmtitle=").append(codificar(categoria))
                    .append("&cmnamespace=0")
                    .append("&cmlimit=500");

            if (continuar != null) {
                url.append("&cmcontinue=").append(codificar(continuar));
            }

            JSONObject raiz = new JSONObject(descargarTexto(url.toString()));
            JSONArray miembros = raiz.getJSONObject("query")
                    .getJSONArray("categorymembers");

            for (int i = 0; i < miembros.length(); i++) {
                String titulo = miembros.getJSONObject(i).getString("title").trim();
                if (titulo.startsWith("Lista ") || titulo.startsWith("Anexo:")) {
                    continue;
                }
                List<String> series = destino.computeIfAbsent(
                        titulo, k -> new ArrayList<>());
                if (!series.contains(etiquetaSerie)) {
                    series.add(etiquetaSerie);
                }
            }

            JSONObject contObj = raiz.optJSONObject("continue");
            continuar = contObj != null ? contObj.optString("cmcontinue", null) : null;
            paginasLeidas++;
        } while (continuar != null && paginasLeidas < 4);
    }

    public void obtenerDetalle(String titulo, boolean forzarRed,
                               Respuesta<ResultadoCarga<DetallePersonaje>> respuesta) {
        ejecutar(() -> {
            if (!forzarRed) {
                DetallePersonaje enCache = leerDetalleCache(titulo);
                if (enCache != null) {
                    return new ResultadoCarga<>(enCache, true);
                }
            }

            String url = API + "?action=query&format=json&formatversion=2"
                    + "&redirects=1"
                    + "&prop=" + codificar("extracts|pageimages|info|revisions")
                    + "&exintro=1&explaintext=1&exsentences=4"
                    + "&piprop=thumbnail&pithumbsize=480"
                    + "&inprop=url"
                    + "&rvprop=content&rvslots=main"
                    + "&titles=" + codificar(titulo);

            JSONObject pagina = new JSONObject(descargarTexto(url))
                    .getJSONObject("query")
                    .getJSONArray("pages")
                    .getJSONObject(0);

            if (pagina.optBoolean("missing")) {
                throw new IOException("No existe el registro de «" + titulo + "»");
            }

            String tituloFinal = pagina.getString("title");
            String descripcion = pagina.optString("extract", "").trim();
            if (descripcion.isEmpty()) {
                JSONArray revisiones = pagina.optJSONArray("revisions");
                if (revisiones != null && revisiones.length() > 0) {
                    String wiki = revisiones.getJSONObject(0)
                            .getJSONObject("slots")
                            .getJSONObject("main")
                            .optString("content", "");
                    descripcion = limpiarWikitexto(wiki);
                }
            }
            descripcion = depurarBiografia(descripcion, tituloFinal);

            JSONObject miniatura = pagina.optJSONObject("thumbnail");
            DetallePersonaje detalle = new DetallePersonaje(
                    tituloFinal,
                    descripcion,
                    miniatura != null ? miniatura.getString("source") : null,
                    pagina.optString("fullurl", "https://dragonball.fandom.com/es/"));

            guardarDetalleCache(titulo, detalle);
            return new ResultadoCarga<>(detalle, false);
        }, respuesta);
    }

    private DetallePersonaje leerDetalleCache(String titulo) {
        String raw = cache.getString(PREFIJO_DETALLE + titulo, null);
        if (raw == null) {
            return null;
        }
        try {
            JSONObject obj = new JSONObject(raw);
            String img = obj.optString("i", "");
            return new DetallePersonaje(
                    obj.getString("t"),
                    obj.getString("d"),
                    img.isEmpty() ? null : img,
                    obj.getString("u"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private void guardarDetalleCache(String titulo, DetallePersonaje d) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("t", d.getTitulo());
            obj.put("d", d.getDescripcion());
            obj.put("i", d.getUrlImagen() != null ? d.getUrlImagen() : "");
            obj.put("u", d.getUrlPagina());
            cache.edit().putString(PREFIJO_DETALLE + titulo, obj.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static String depurarBiografia(String texto, String tituloPersonaje) {
        if (texto == null || texto.trim().isEmpty()) {
            return "";
        }
        String limpio = texto
                .replaceAll("\\(\\s*[,;:\\-\\s]*\\)", "")
                .replaceAll("\\s+([,.;:])", "$1")
                .replaceAll("\\s{2,}", " ")
                .trim();

        boolean empiezaConComa = limpio.startsWith(",");
        limpio = limpio.replaceAll("^[\\s,;:\\-–—\\.]+", "").trim();

        if (limpio.isEmpty()) {
            return "";
        }
        if (empiezaConComa) {
            return tituloPersonaje + ", " + limpio;
        }
        if (Character.isLowerCase(limpio.charAt(0))) {
            return tituloPersonaje + " " + limpio;
        }
        return limpio;
    }

    private static String limpiarWikitexto(String wiki) {
        String sinPlantillas = wiki;
        int prevLen;
        do {
            prevLen = sinPlantillas.length();
            sinPlantillas = sinPlantillas.replaceAll("\\{\\{[^{}]*\\}\\}", "");
        } while (sinPlantillas.length() != prevLen);

        sinPlantillas = sinPlantillas
                .replaceAll("\\[\\[(?:Archivo|File|Imagen):[^\\]]+\\]\\]", "")
                .replaceAll("\\[\\[[^\\]|]+\\|([^\\]]+)\\]\\]", "$1")
                .replaceAll("\\[\\[([^\\]]+)\\]\\]", "$1")
                .replaceAll("'{2,3}", "")
                .replaceAll("<[^>]+>", "");

        for (String linea : sinPlantillas.split("\n")) {
            String limpia = linea.trim();
            if (limpia.length() > 45 && !limpia.startsWith("|")
                    && !limpia.startsWith("!") && !limpia.startsWith("=")) {
                return limpia;
            }
        }
        return "";
    }

    public void descargarImagen(String url, Respuesta<Bitmap> respuesta) {
        ejecutar(() -> {
            HttpURLConnection conexion = abrir(url);
            try (InputStream entrada = conexion.getInputStream()) {
                Bitmap imagen = BitmapFactory.decodeStream(entrada);
                if (imagen == null) {
                    throw new IOException("No se pudo decodificar la imagen");
                }
                return imagen;
            } finally {
                conexion.disconnect();
            }
        }, respuesta);
    }

    public void cerrar() {
        hilos.shutdownNow();
        hiloPrincipal.removeCallbacksAndMessages(null);
    }

    private <T> void ejecutar(Tarea<T> tarea, Respuesta<T> respuesta) {
        if (hilos.isShutdown()) {
            return;
        }
        hilos.execute(() -> {
            try {
                T resultado = tarea.ejecutar();
                hiloPrincipal.post(() -> respuesta.exito(resultado));
            } catch (Exception causa) {
                hiloPrincipal.post(() -> respuesta.error(causa));
            }
        });
    }

    private static String descargarTexto(String url) throws IOException {
        HttpURLConnection conexion = abrir(url);
        try {
            int codigo = conexion.getResponseCode();
            if (codigo != HttpURLConnection.HTTP_OK) {
                throw new IOException("Wiki respondió HTTP " + codigo);
            }
            InputStreamReader flujo = new InputStreamReader(
                    conexion.getInputStream(), StandardCharsets.UTF_8);
            try (BufferedReader lector = new BufferedReader(flujo)) {
                StringBuilder texto = new StringBuilder();
                char[] bufer = new char[8192];
                int leidos;
                while ((leidos = lector.read(bufer)) != -1) {
                    texto.append(bufer, 0, leidos);
                }
                return texto.toString();
            }
        } finally {
            conexion.disconnect();
        }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection conexion =
                (HttpURLConnection) URI.create(url).toURL().openConnection();
        conexion.setConnectTimeout(TIEMPO_ESPERA_MS);
        conexion.setReadTimeout(TIEMPO_ESPERA_MS);
        conexion.setRequestProperty("User-Agent", AGENTE);
        return conexion;
    }

    private static String codificar(String valor) throws UnsupportedEncodingException {
        return URLEncoder.encode(valor, "UTF-8");
    }
}