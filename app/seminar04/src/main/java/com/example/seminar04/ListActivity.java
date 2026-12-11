package com.example.seminar04;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public class ListActivity extends AppCompatActivity {

    public static final int REQUEST_CODE_EDIT = 100;


    private final ArrayList<Barca> listaCompleta = new ArrayList<>();

    private final ArrayList<Barca> listaAfisata = new ArrayList<>();

    private BarcaAdapter adapter;
    private BarcaDao dao;

    private EditText etCautare;
    private TextView tvTotal;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);

        dao = AppDatabase.getInstance(this).barcaDao();

        ArrayList<Barca> dinIntent = getIntent().getParcelableArrayListExtra("lista");
        if (dinIntent != null) {
            listaCompleta.addAll(dinIntent);
        }
        listaAfisata.addAll(listaCompleta);

        adapter = new BarcaAdapter(listaAfisata, this, R.layout.item_barca);
        ListView lv = findViewById(R.id.listView);
        lv.setAdapter(adapter);

        etCautare = findViewById(R.id.et_cautare);
        tvTotal = findViewById(R.id.tv_total);

        findViewById(R.id.btn_cauta_marca).setOnClickListener(v -> cautaDupaMarca());
        findViewById(R.id.btn_min_locuri).setOnClickListener(v -> cautaDupaLocuri());
        findViewById(R.id.btn_toate).setOnClickListener(v -> afiseazaToate());
        findViewById(R.id.btn_sterge_tot).setOnClickListener(v -> confirmaStergereTot());


        lv.setOnItemClickListener((parent, view, position, id) -> {
            Barca barcaSelectata = listaAfisata.get(position);
            Intent intentEdit = new Intent(ListActivity.this, AddActivity.class);
            intentEdit.putExtra("barca_de_editat", barcaSelectata);
            intentEdit.putExtra("pozitie", position);
            startActivityForResult(intentEdit, REQUEST_CODE_EDIT);
        });


        lv.setOnItemLongClickListener((parent, view, position, id) -> {
            final Barca barca = listaAfisata.get(position);
            AppDatabase.executor.execute(() -> {
                dao.delete(barca);
                runOnUiThread(() -> {
                    eliminaDupaId(listaAfisata, barca.getId());
                    eliminaDupaId(listaCompleta, barca.getId());
                    adapter.notifyDataSetChanged();
                    trimiteRezultat();
                    actualizeazaTotal();
                    Toast.makeText(ListActivity.this,
                            "S-a șters: " + barca.getMarca(), Toast.LENGTH_SHORT).show();
                });
            });
            return true;
        });

        incarcaDinBazaDeDate();
    }


    private void incarcaDinBazaDeDate() {
        AppDatabase.executor.execute(() -> {
            final List<Barca> dinBd = dao.getAll();
            runOnUiThread(() -> {
                for (Barca b : dinBd) {

                    if (!contineId(listaCompleta, b.getId())) {
                        listaCompleta.add(b);
                    }
                }
                listaAfisata.clear();
                listaAfisata.addAll(listaCompleta);
                adapter.notifyDataSetChanged();
                trimiteRezultat();
                actualizeazaTotal();
            });
        });
    }


    private void cautaDupaMarca() {
        final String marca = etCautare.getText().toString().trim();
        if (marca.isEmpty()) {
            Toast.makeText(this, "Introdu o marcă", Toast.LENGTH_SHORT).show();
            return;
        }
        AppDatabase.executor.execute(() -> {
            final List<Barca> rezultat = dao.getByMarca(marca);
            runOnUiThread(() -> afiseaza(rezultat, rezultat.size() + " bărci cu marca " + marca));
        });
    }


    private void cautaDupaLocuri() {
        final int minLocuri;
        try {
            minLocuri = Integer.parseInt(etCautare.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Introdu un număr de locuri", Toast.LENGTH_SHORT).show();
            return;
        }
        AppDatabase.executor.execute(() -> {
            final List<Barca> rezultat = dao.getCuMinimLocuri(minLocuri);
            runOnUiThread(() -> afiseaza(rezultat, rezultat.size() + " bărci cu cel puțin " + minLocuri + " locuri"));
        });
    }


    private void afiseazaToate() {
        etCautare.setText("");
        AppDatabase.executor.execute(() -> {
            final List<Barca> toate = dao.getAll();
            runOnUiThread(() -> afiseaza(toate, null));
        });
    }


    private void confirmaStergereTot() {
        new AlertDialog.Builder(this)
                .setTitle("Ștergere")
                .setMessage("Ștergi toate bărcile din baza de date?")
                .setPositiveButton("Da", (d, w) -> AppDatabase.executor.execute(() -> {
                    dao.deleteAll();
                    runOnUiThread(() -> {
                        listaCompleta.clear();
                        listaAfisata.clear();
                        adapter.notifyDataSetChanged();
                        trimiteRezultat();
                        actualizeazaTotal();
                    });
                }))
                .setNegativeButton("Nu", null)
                .show();
    }


    private void actualizeazaTotal() {
        AppDatabase.executor.execute(() -> {
            final int total = dao.count();
            runOnUiThread(() -> tvTotal.setText("Total în baza de date: " + total));
        });
    }

    private void afiseaza(List<Barca> barci, @Nullable String mesaj) {
        listaAfisata.clear();
        listaAfisata.addAll(barci);
        adapter.notifyDataSetChanged();
        if (mesaj != null) {
            Toast.makeText(this, mesaj, Toast.LENGTH_SHORT).show();
        }
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_EDIT && resultCode == RESULT_OK && data != null) {
            final Barca barcaModificata = data.getParcelableExtra("barca");
            if (barcaModificata == null) {
                return;
            }

            AppDatabase.executor.execute(() -> {
                dao.update(barcaModificata);
                final Barca dinBd = dao.getById(barcaModificata.getId());

                runOnUiThread(() -> {
                    Barca deAfisat = (dinBd != null) ? dinBd : barcaModificata;
                    inlocuiesteDupaId(listaCompleta, deAfisat);
                    inlocuiesteDupaId(listaAfisata, deAfisat);
                    adapter.notifyDataSetChanged();
                    trimiteRezultat();
                    Toast.makeText(ListActivity.this,
                            "Modificat în BD: " + deAfisat.getMarca(), Toast.LENGTH_SHORT).show();
                });
            });
        }
    }

    private void trimiteRezultat() {
        Intent resultIntent = new Intent();
        resultIntent.putParcelableArrayListExtra("lista_actualizata", listaCompleta);
        setResult(RESULT_OK, resultIntent);
    }

    private static boolean contineId(List<Barca> lista, long id) {
        for (Barca b : lista) {
            if (b.getId() == id) {
                return true;
            }
        }
        return false;
    }

    private static void eliminaDupaId(List<Barca> lista, long id) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId() == id) {
                lista.remove(i);
                return;
            }
        }
    }

    private static void inlocuiesteDupaId(List<Barca> lista, Barca noua) {
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId() == noua.getId()) {
                lista.set(i, noua);
                return;
            }
        }
    }
}