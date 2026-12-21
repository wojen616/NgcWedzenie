// Testy regresyjne obliczeń kalkulatorów i sprawdzania danych.
// Uruchamia je tests\run-tests.ps1: wkleja ten plik do kopii app\index.html i otwiera ją
// w przeglądarce Edge/Chrome bez okna. Wynik trafia do elementu pre o id test-results.
(function () {
  const lines = [];
  let pass = 0, fail = 0;
  const near = (a, b, eps) => Math.abs(a - b) <= (eps === undefined ? 1e-9 : eps);
  function t(name, fn) {
    try {
      const r = fn();
      if (r === true) { pass++; return; }
      fail++; lines.push("NIE: " + name + (r === false || r === undefined ? "" : " → " + JSON.stringify(r)));
    } catch (e) {
      fail++; lines.push("NIE: " + name + " → wyjątek: " + e.message);
    }
  }
  const val = id => document.getElementById(id);
  const setVal = (id, v) => { val(id).value = v; val(id).dispatchEvent(new Event("input", { bubbles: true })); };
  const msg = id => val(id + "-msg").textContent;

  /* ---------- parseNumber i checkValue ---------- */
  t("parseNumber: przecinek", () => parseNumber("1,5").value === 1.5);
  t("parseNumber: spacje", () => parseNumber(" 2 ").value === 2);
  t("parseNumber: ,5", () => parseNumber(",5").value === 0.5);
  t("parseNumber: puste", () => parseNumber("").error === "empty");
  t("parseNumber: litery", () => parseNumber("abc").error === "invalid");
  t("parseNumber: 1,2,3", () => parseNumber("1,2,3").error === "invalid");
  t("parseNumber: zapis 1e3", () => parseNumber("1e3").error === "invalid");
  t("parseNumber: ujemna", () => parseNumber("-1").error === "negative");
  t("parseNumber: z jednostką", () => parseNumber("2 kg").error === "invalid");
  t("checkValue: zero masy to błąd", () => /większa od zera/.test(checkValue("0", FIELD.mass).error));
  t("checkValue: zero soli dodatkowej dozwolone", () => checkValue("0", FIELD.drySalt).value === 0);
  t("checkValue: masa > 1000", () => /1000/.test(checkValue("1001", FIELD.mass).error));
  t("checkValue: sól ponad nasycenie", () => /nie rozpuści/.test(checkValue("351", FIELD.brineSalt).error));
  t("checkValue: 350 g/l jeszcze dozwolone", () => checkValue("350", FIELD.brineSalt).value === 350);
  t("checkValue: azotyn > 1%", () => /opakowanie/.test(checkValue("1,5", FIELD.nitrite).error));
  t("checkValue: ujemna", () => /ujemna/.test(checkValue("-3", FIELD.wetWater).error));

  /* ---------- Zwykła solanka: g na 1 l wody ---------- */
  t("solanka 1 kg × 60 g/l × 1 l/kg", () => { const r = brineCalc(1, 60, 1); return near(r.waterL, 1) && near(r.saltG, 60) && near(r.pctOfWater, 6) && near(r.pctOfBrine, 60 / 1060 * 100) || r; });
  t("solanka 0,3 kg → 0,3 l i 18 g", () => { const r = brineCalc(0.3, 60, 1); return near(r.waterL, 0.3) && near(r.saltG, 18) || r; });
  t("solanka 2,5 kg × 80 g/l × 1,2 l/kg → 3 l i 240 g", () => { const r = brineCalc(2.5, 80, 1.2); return near(r.waterL, 3) && near(r.saltG, 240) || r; });
  t("solanka: % solanki < % wody", () => { const r = brineCalc(1, 100, 1); return r.pctOfBrine < r.pctOfWater && near(r.pctOfBrine, 100 / 1100 * 100) || r; });
  t("solanka: proporcjonalność", () => near(brineCalc(4, 70, 1).saltG, 4 * brineCalc(1, 70, 1).saltG));

  /* ---------- Peklowanie na mokro ---------- */
  t("mokro 3 kg × 70 g/l × 0,5 l/kg → 1,5 l i 105 g", () => { const r = cureWetCalc(3, 70, 0.5); return near(r.waterL, 1.5) && near(r.peklG, 105) && near(r.perKgInBrine, 35) || r; });
  t("mokro janwedzi 117 g/l × 0,4 l/kg → 46,8 g na 1 kg", () => near(cureWetCalc(1, 117, 0.4).perKgInBrine, 46.8));
  t("mokro Tradismak 87 g/l × 0,6 l/kg ≈ 52 g na 1 kg", () => near(cureWetCalc(1, 87, 0.6).perKgInBrine, 52.2));
  t("mokro: % całej zalewy", () => near(cureWetCalc(1, 70, 0.5).pctOfBrine, 35 / 535 * 100));

  /* ---------- Peklowanie na sucho: % masy mięsa ---------- */
  t("sucho 1 kg × 2% → 20 g", () => near(cureDryCalc(1, 2, 0, 0.6).peklG, 20));
  t("sucho 2% przy 0,6% azotynu → 120 mg NaNO₂ i 80 mg NO₂⁻, bez przekroczenia", () => { const r = cureDryCalc(1, 2, 0, 0.6); return near(r.nano2PerKg, 120) && near(r.no2PerKg, 80, 0.05) && !r.overAddedLimit || r; });
  t("sucho 2,5% → 100 mg NO₂⁻, przekroczenie 80", () => { const r = cureDryCalc(1, 2.5, 0, 0.6); return near(r.no2PerKg, 100, 0.05) && r.overAddedLimit || r; });
  t("sucho 1,6% (IBPRS) → 64 mg NO₂⁻", () => near(cureDryCalc(1, 1.6, 0, 0.6).no2PerKg, 64, 0.05));
  t("sucho 0,8% + 0,8% soli → 8 + 8 g/kg, 32 mg NO₂⁻, razem 1,6%", () => { const r = cureDryCalc(2, 0.8, 0.8, 0.6); return near(r.peklG, 16) && near(r.saltG, 16) && near(r.no2PerKg, 32, 0.05) && near(r.totalSaltPct, 1.6) || r; });
  t("sucho: azotyn nie zależy od masy", () => near(cureDryCalc(5, 2, 0, 0.5).no2PerKg, cureDryCalc(1, 2, 0, 0.5).no2PerKg));
  t("przelicznik NaNO₂ → NO₂⁻ ≈ 0,667", () => near(NO2_PER_NANO2, 0.6668, 0.0005));

  /* ---------- Łyżki i zaokrąglenia ---------- */
  t("18 g soli = 1 łyżka", () => saltSpoons(18) === 1);
  t("60 g soli ≈ 3¼ łyżki", () => saltSpoons(60) === 3.25);
  t("spoonsText(18)", () => /1 łyżka/.test(spoonsText(18)));
  t("spoonsText(5) w łyżeczkach", () => /łyżeczk/.test(spoonsText(5)));
  t("resultText: 0,4 szt. → 1 szt. z ostrzeżeniem", () => { const r = resultText(0.4, "szt"); return r.main === "1 szt." && r.round && r.round.warn || r; });
  t("resultText: 0,05 łyżeczki → szczypta", () => resultText(0.05, "lyzeczka", 6).main === "szczypta");
  t("resultText: 1500 g → 1,5 kg", () => resultText(1500, "g").main === "1,5 kg");
  t("resultText: 250 ml", () => resultText(0.25, "l").main === "250 ml");

  /* ---------- Sprawdzanie przepisów i import ---------- */
  const ok = { name: "Test", baseKg: 1, ingredients: [{ name: "Sól", amount: 20, unit: "g" }] };
  t("cleanRecipe: poprawny", () => typeof cleanRecipe(ok) === "object");
  t("cleanRecipe: bez nazwy", () => cleanRecipe(Object.assign({}, ok, { name: " " })) === "brak nazwy");
  t("cleanRecipe: masa 0", () => /masa/.test(cleanRecipe(Object.assign({}, ok, { baseKg: 0 }))));
  t("cleanRecipe: masa jako tekst", () => /masa/.test(cleanRecipe(Object.assign({}, ok, { baseKg: "1" }))));
  t("cleanRecipe: nieznana jednostka", () => /jednostka/.test(cleanRecipe(Object.assign({}, ok, { ingredients: [{ name: "x", amount: 1, unit: "garść" }] }))));
  t("cleanRecipe: ilość ujemna", () => /ilość/.test(cleanRecipe(Object.assign({}, ok, { ingredients: [{ name: "x", amount: -1, unit: "g" }] }))));
  t("cleanRecipe: zdjęcie http odrzucone", () => /zdjęcia/.test(cleanRecipe(Object.assign({}, ok, { image: "http://x.pl/a.jpg" }))));
  t("cleanRecipe: za długi opis", () => /opis/.test(cleanRecipe(Object.assign({}, ok, { notes: "a".repeat(LIMITS.notes + 1) }))));
  t("cleanRecipe: nieznane pola pominięte", () => !("evil" in cleanRecipe(Object.assign({}, ok, { evil: 1 }))));
  t("wbudowane: wszystkie poprawne", () => BUILTINS.every(isValidRecipe) || BUILTINS.filter(b => !isValidRecipe(b)).map(b => b.builtin));
  t("wbudowane: nazwy bez powtórzeń", () => new Set(BUILTINS.map(b => b.name.toLowerCase())).size === BUILTINS.length);
  t("import: niepoprawny JSON", () => !!planImport("{nie json").error);
  t("import: plik z nowszej wersji", () => /nowszej/.test(planImport(JSON.stringify({ format: EXPORT_FORMAT + 1, recipes: [ok] })).error));
  t("import: nowy przepis", () => { const p = planImport(JSON.stringify({ format: 1, recipes: [Object.assign({}, ok, { name: "Całkiem nowy test" })] })); return p.add.length === 1 && !p.bad.length || p; });
  t("import: duplikat istniejącego pominięty", () => { const r = state.recipes[0]; const p = planImport(JSON.stringify({ format: 1, recipes: [cleanRecipe(r)] })); return p.same.length === 1 && !p.add.length || p; });
  t("import: ta sama nazwa, inna treść → kopia pod nową nazwą", () => { const r = cleanRecipe(state.recipes[0]); r.baseKg = r.baseKg + 1; const p = planImport(JSON.stringify([r])); return p.add.length === 1 && p.add[0].renamedFrom === r.name && p.add[0].recipe.name !== r.name || p; });
  t("import: zły przepis zgłoszony", () => planImport(JSON.stringify([{ name: "Zły", baseKg: 1, ingredients: [] }])).bad.length === 1);

  /* ---------- Aktualizacja notek wędzenia na zimno w zapisanych przepisach (META 4) ---------- */
  t("migracja 4: stare notki podmienione, własna treść zostaje", () => {
    const saved = localStorage.getItem(STORAGE_KEY);
    const [oldSafe, newSafe] = NOTE_FIXES_V4.find(([from]) => from.indexOf("surowego") < 0 && from.indexOf("surowy drób") >= 0) || NOTE_FIXES_V4[1];
    const duck = BUILTINS.find(b => b.builtin === "tradismak-filety-z-kaczki-surowe-wedzone");
    const oldNotes = oldSafe + "\nAutor sam pisze, że dla pełnego bezpieczeństwa filety najlepiej po wędzeniu sparzyć.\nMoja własna uwaga.";
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ metaVersion: 3, seenBuiltins: BUILTINS.map(b => b.builtin),
      recipes: [{ id: "k1", builtin: duck.builtin, name: duck.name, baseKg: 1, ingredients: duck.ingredients, notes: oldNotes }] }));
    load();
    const r = state.recipes.find(x => x.id === "k1");
    const ok = r.notes === newSafe + "\nMoja własna uwaga." && state.metaVersion === META_VERSION && !/sparzyć|Nie podawać|Bezpieczniej/.test(r.notes);
    if (saved === null) localStorage.removeItem(STORAGE_KEY); else localStorage.setItem(STORAGE_KEY, saved);
    load();
    return ok || r.notes;
  });
  t("migracja 5: notki z wersji 1.12 dostają etykietę i nową kolejność", () => {
    const saved = localStorage.getItem(STORAGE_KEY);
    const [from, to] = NOTE_FIXES_V5[0];
    const b0 = BUILTINS.find(b => b.notes.indexOf(to) >= 0);
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ metaVersion: 4, seenBuiltins: BUILTINS.map(b => b.builtin),
      recipes: [{ id: "k2", builtin: b0.builtin, name: b0.name, baseKg: b0.baseKg, ingredients: b0.ingredients, notes: from + "\nX" }] }));
    load();
    const r = state.recipes.find(x => x.id === "k2");
    const ok = r.notes === to + "\nX";
    if (saved === null) localStorage.removeItem(STORAGE_KEY); else localStorage.setItem(STORAGE_KEY, saved);
    load();
    return ok || r.notes;
  });
  t("migracja 6: filet z kurczaka podpisany NOMART.PL, zmienione ręcznie źródło zostaje", () => {
    const saved = localStorage.getItem(STORAGE_KEY);
    const b0 = BUILTINS.find(b => b.builtin === "filet-z-kurczaka");
    const f = SOURCE_FIXES_V6["filet-z-kurczaka"].from;
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ metaVersion: 5, seenBuiltins: BUILTINS.map(b => b.builtin), recipes: [
      { id: "c1", builtin: b0.builtin, name: b0.name, baseKg: b0.baseKg, ingredients: b0.ingredients, source: f.source, author: f.author },
      { id: "c2", builtin: b0.builtin, name: b0.name + " (moja)", baseKg: b0.baseKg, ingredients: b0.ingredients, source: "mój zeszyt", author: f.author }] }));
    load();
    const r1 = state.recipes.find(x => x.id === "c1"), r2 = state.recipes.find(x => x.id === "c2");
    const ok = r1.source === b0.source && r1.author === "NOMART.PL (YouTube)" && /UNSwuOvOopI/.test(r1.source) && r2.source === "mój zeszyt";
    if (saved === null) localStorage.removeItem(STORAGE_KEY); else localStorage.setItem(STORAGE_KEY, saved);
    load();
    return ok || [r1.source, r1.author, r2.source];
  });
  t("migracja 7: boczek, karkówka i schab podpisane twórcami", () => {
    const saved = localStorage.getItem(STORAGE_KEY);
    const ids = Object.keys(SOURCE_FIXES_V7);
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ metaVersion: 6, seenBuiltins: BUILTINS.map(b => b.builtin),
      recipes: ids.map((id, i) => { const b = BUILTINS.find(x => x.builtin === id); return { id: "y" + i, builtin: id, name: b.name, baseKg: b.baseKg, ingredients: b.ingredients, source: SOURCE_FIXES_V7[id].from.source, author: SOURCE_FIXES_V7[id].from.author }; }) }));
    load();
    const ok = ids.length === 3 && ids.every((id, i) => { const r = state.recipes.find(x => x.id === "y" + i); const b = BUILTINS.find(x => x.builtin === id); return r.source === b.source && r.author === b.author && /youtube\.com\/watch/.test(r.source); });
    if (saved === null) localStorage.removeItem(STORAGE_KEY); else localStorage.setItem(STORAGE_KEY, saved);
    load();
    return ok;
  });
  t("przyciski do twórcy: film YouTube i kanał", () => {
    const b = BUILTINS.find(x => x.builtin === "schab-wedzony");
    const h = sourceButtons(b);
    return /▶ Film u twórcy/.test(h) && h.includes('href="https://www.youtube.com/watch?v=_Xq1IZf8DdU"') && h.includes("@Gotujtosam") && /Kanał twórcy/.test(h);
  });
  t("przyciski do twórcy: blog to „Przepis u twórcy”, własny bez przycisków", () => {
    const tr = BUILTINS.find(x => x.author === AUTHOR_TRADISMAK);
    const own = { name: "x", source: "od dziadka", author: "Przepis własny" };
    return /🔗 Przepis u twórcy/.test(sourceButtons(tr)) && sourceButtons(own) === "" && sourceButtons({}) === "";
  });
  t("każdy przepis z YouTube ma kanał twórcy", () => { const bad = BUILTINS.filter(b => /YouTube/.test(b.author || "") && !AUTHOR_PAGES[b.author]).map(b => b.builtin); return !bad.length || bad; });
  t("fermentacja: 2 kg, 2,5%, 0,2 g/kg, 5 g/kg, 30% ubytku", () => {
    const r = fermentCalc(2, 2.5, 0.2, 5, 30, 0.6);
    return near(r.peklG, 50) && near(r.cultureG, 0.4) && near(r.sugarG, 10) && near(r.targetKg, 1.4) && near(r.saltFinalPct, 2.5 / 0.7) && near(r.nano2PerKg, 150) && r.overAddedLimit === true;
  });
  t("fermentacja: 1,6% peklosoli z 0,6% azotynu = 96 mg/kg NaNO2", () => { const r = fermentCalc(1, 1.6, 0, 0, 30, 0.6); return near(r.nano2PerKg, 96) && r.cultureG === 0; });
  t("fermentacja: pola – zero kultury i cukru dozwolone, zero ubytku nie", () =>
    checkValue("0", FIELD.culture).value === 0 && checkValue("0", FIELD.sugar).value === 0 && !!checkValue("0", FIELD.loss).error && !!checkValue("80", FIELD.loss).error && !!checkValue("", FIELD.fermPekl).error);
  t("fermentacja: ekran z etykietą TESTOWE i źródłami", () => {
    renderFerment();
    const html = document.getElementById("app").innerHTML;
    const ok = /TESTOWE – nie zweryfikowane przez autora aplikacji/.test(html) && /Wędlina dojrzewająca/.test(html) && html.includes(SRC.wojciak2011.url) && /Masa docelowa po suszeniu/.test(document.getElementById("f-results").innerText);
    const el = document.getElementById("f-mass"); el.value = "abc"; el.dispatchEvent(new Event("input"));
    const err = /poprawna liczba/.test(document.getElementById("f-mass-msg").textContent);
    el.value = "1"; el.dispatchEvent(new Event("input"));
    return ok && err && /TEST/.test(toolsRow()) && /id="tool-ferm"/.test(toolsRow());
  });
  t("każdy wbudowany przepis ma twórcę i źródło", () => { const bad = BUILTINS.filter(b => !b.author || !b.source || /link nieznany/.test(b.source)).map(b => b.builtin); return !bad.length || bad; });
  t("notki: bez pouczeń w żadnym przepisie", () => {
    const bad = BUILTINS.filter(b => /nie podawać|bezpieczniej|dla pewności|pełnego bezpieczeństwa|kto woli|nie są dla|nie jest dla/i.test(b.notes)).map(b => b.builtin);
    return !bad.length || bad;
  });
  t("notki wyrobów surowych: etykieta, potem pochodzenie, świeżość i higiena", () => {
    const raw = BUILTINS.filter(b => /^⚠ (Wędlina dojrzewająca|Ryba wędzona na zimno)/.test(b.notes));
    const bad = raw.filter(b => !/^⚠ [^\n]*?\. Najważniejsze są pochodzenie (mięsa|ryby), (jego|jej) świeżość i higiena pracy/.test(b.notes)).map(b => b.builtin);
    return raw.length >= 20 && !bad.length || { n: raw.length, bad };
  });

  /* ---------- Interfejs kalkulatora solanki ---------- */
  renderBrine();
  setVal("b-mass", "1"); setVal("b-salt", "60"); setVal("b-water", "1");
  t("UI solanka: wynik 1 l i 60 g", () => /1 l/.test(val("b-results").textContent) && /60 g/.test(val("b-results").textContent) || val("b-results").textContent);
  t("UI solanka: pokazany % wody i % solanki", () => /6% wagi wody/.test(val("b-results").textContent) && /5,66% całej solanki/.test(val("b-results").textContent) || val("b-results").textContent);
  setVal("b-mass", "");
  t("UI solanka: puste pole", () => /Wpisz masę/.test(msg("b-mass")) && val("b-mass").getAttribute("aria-invalid") === "true" && /Popraw/.test(val("b-results").textContent));
  setVal("b-mass", "0");
  t("UI solanka: zero", () => /większa od zera/.test(msg("b-mass")));
  setVal("b-mass", "-2");
  t("UI solanka: ujemna", () => /ujemna/.test(msg("b-mass")));
  setVal("b-mass", "abc");
  t("UI solanka: litery", () => /poprawna liczba/.test(msg("b-mass")));
  setVal("b-mass", "2"); setVal("b-salt", "400");
  t("UI solanka: ponad nasycenie", () => /nie rozpuści/.test(msg("b-salt")));
  setVal("b-salt", "150");
  t("UI solanka: ostrzeżenie poza zakresem źródeł", () => /Poza zakresem/.test(val("b-results").textContent));
  t("UI solanka: zastrzeżenie o bezpieczeństwie", () => /nie oznacza/.test(app.textContent) && /nie<\/strong> wyznacza/.test(app.innerHTML));
  t("UI solanka: odnośniki do źródeł przy twierdzeniach", () => app.querySelectorAll("a.cite").length >= 5);
  val("b-reset").click();
  t("UI solanka: przywrócenie domyślnych", () => val("b-salt").value === "60" && val("b-mass").value === "1");

  /* ---------- Interfejs kalkulatora peklowania ---------- */
  renderCuring();
  val("c-reset").click();
  setVal("c-mass", "3");
  t("UI peklowanie mokro: 1,5 l i 105 g", () => /1,5 l/.test(val("c-results").textContent) && /105 g/.test(val("c-results").textContent) || val("c-results").textContent);
  t("UI peklowanie mokro: informacja, że to nie wchłonięta ilość", () => /nie tyle wchłonie mięso/.test(val("c-results").textContent));
  const dry = document.querySelector('input[name="c-method"][value="sucho"]');
  dry.checked = true; dry.dispatchEvent(new Event("change", { bubbles: true }));
  t("UI peklowanie sucho: widoczne pola na sucho", () => !val("c-dry").hidden && val("c-wet").hidden);
  setVal("c-mass", "1"); setVal("c-dpekl", "2");
  t("UI peklowanie sucho 2%: 20 g, bez przekroczenia", () => /20 g/.test(val("c-results").textContent) && !val("c-results").querySelector(".error-box") || val("c-results").textContent);
  setVal("c-dpekl", "3");
  t("UI peklowanie sucho 3%: ostrzeżenie o 80 mg/kg", () => !!val("c-results").querySelector(".error-box"));
  setVal("c-dsalt", "");
  t("UI peklowanie: puste pole soli dodatkowej", () => /Wpisz 0/.test(msg("c-dsalt")));
  t("UI peklowanie: zastrzeżenia i źródła", () => /nie potwierdza/.test(app.textContent) && app.querySelectorAll("a.cite").length >= 8);
  val("c-reset").click();
  t("UI peklowanie: zapis stanu", () => state.cure && state.cure.dryPekl === CURE_DEFAULTS.dryPekl);

  const out = document.createElement("pre");
  out.id = "test-results";
  out.textContent = "WYNIK: " + pass + " zaliczonych, " + fail + " niezaliczonych\n" + lines.join("\n");
  document.body.appendChild(out);
})();
