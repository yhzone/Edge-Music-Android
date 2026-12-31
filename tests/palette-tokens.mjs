// Offline differential against local, unmodified SparkUI v1.3.0 and Core checkouts.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {stripTypeScriptTypes} from 'node:module';

const [spark, core, samples] = process.argv.slice(2);
const read = file => fs.readFileSync(file, 'utf8');
assert.equal(JSON.parse(read(`${spark}/oh-package.json5`)).version, '1.3.0');

// Join the modules, removing ArkUI observation and import plumbing only. No UI is attached:
// commits run immediately and the OS theme bridge is a no-op. The controller, CSS parser,
// resolver, OKLCh conversion, cover CSS and Appearance.apply all execute upstream code.
const files = ['color/SparkColor', 'presets/Presets', 'css/ThemeSource', 'css/ThemeCssParser',
  'css/ThemeValues', 'tokens/SparkColors', 'tokens/SparkShadow', 'tokens/SparkComponentTokens',
  'tokens/SparkTheme', 'css/ThemeResolver', 'SparkThemeController'];
const source = [...files.map(f => read(`${spark}/src/main/ets/theme/${f}.ets`)),
  read(`${core}/ets/theme/Palette.ets`), read(`${core}/ets/theme/Appearance.ets`)]
  .join('\n').replace(/^(?:import |export \{).*$/gm, '').replace(/@(ObservedV2|Trace|Computed)\b/g, '');
const shim = `
  const SparkAnim = {commit: fn => fn()};
  const SystemThemeBridge = {toCustomTheme: () => ({}), applyDefault() {}};
  export const SparkUI = {themes: new SparkThemeController()};
`;
const js = stripTypeScriptTypes(source, {mode: 'transform'}) + shim;
const {SparkUI: {themes}, SPARK_ACCENTS, Appearance, palette} =
  await import('data:text/javascript;base64,' + Buffer.from(js).toString('base64'));
assert.equal(themes.preset, 'neutral');
assert.equal(new Appearance().accent, 'blue');

const resources = dir => Object.fromEntries(JSON.parse(read(`${core}/resources/${dir}/element/color.json`))
  .color.map(({name, value}) => [name, value.replace(/^#(?=[a-f\d]{6}$)/i, '#FF')]));
const app = {light: resources('base'), dark: resources('dark')};
const coreKeys = ['canvas', 'surface', 'ink', 'muted', 'vinyl', 'groove'];
const sparkKeys = ['background', 'foreground', 'card', 'muted', 'mutedForeground', 'secondary',
  'secondaryForeground', 'border', 'input', 'primary', 'primaryForeground', 'ring',
  'chart1', 'chart2', 'chart3', 'chart4'];
const covers = {light: {red: 0x12, green: 0x34, blue: 0x56}, dark: {red: 0xfb, green: 0xcd, blue: 0x40}};
const lines = read(samples).trim().split('\n');
let i = 0;
for (const name of SPARK_ACCENTS) {
  for (const mode of ['light', 'dark']) {
    const css = palette(covers[mode], covers[mode]);
    assert.ok(css);
    for (const stage of ['preset', 'cover', 'reset']) {
      new Appearance(mode, name, stage === 'cover').apply(css);
      assert.deepEqual(themes.diagnostics, []);
      const values = [...coreKeys.map(k => app[mode][k]), ...sparkKeys.map(k => themes.theme.colors[k])];
      const expected = [mode, name, stage, ...values.map(c => c.slice(1).toUpperCase())];
      assert.deepEqual(lines[i++].split(' '), expected, `${mode}/${name}/${stage}`);
    }
  }
}
assert.equal(i, lines.length);
console.log(`Core + SparkUI v1.3.0 differential: ${i} states x ${coreKeys.length + sparkKeys.length} ARGB tokens matched`);
