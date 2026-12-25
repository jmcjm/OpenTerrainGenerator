package main

import (
	"archive/zip"
	"bytes"
	"encoding/json/v2"
	"io"
	"os"
	"path/filepath"
	"runtime"
	"strings"
	"testing"

	"go.yaml.in/yaml/v3"
)

func config(lines string) string { return "MajorVersion: 1\nMinorVersion: 2\n" + lines }

// input has the files every case can use.
var input = map[string]string{
	"One/DimensionPresetConfig.ini":   config("RegistryName: MyOne\nDisplayName: \"One\" \\ \x01ą\nAuthor: Ann"),
	"One/Biomes/Plains.bc":            "plains",
	"One/.git/config":                 "hidden",
	"Two/WorldConfig.ini":             config("ShortPresetName: two\nRegistryName: other\nAuthor: Bob"),
	"Dragon's Den #1/WorldConfig.ini": config("RegistryName: den"),
	"Void/WorldConfig.ini":            config("RegistryName: void"),
	"4 Seasons/WorldConfig.ini":       "MinorVersion: 3",
	"NoVersion/WorldConfig.ini":       "RegistryName: noversion",
	"BadVersion/WorldConfig.ini":      "MajorVersion: 1.2",
	"SameId/WorldConfig.ini":          config("RegistryName: two"),
	"Latin/WorldConfig.ini":           config("Author: J\xfcrgen"),
	"Con/WorldConfig.ini":             config("RegistryName: con_lands"),
	"NoConfig/readme.txt":             "",
	"DefaultPreset/WorldConfig.ini":   config(""),
	"both.yaml":                       config("DisplayName: Both\nOverworld:\n  PresetFolderName: One # x\nDimensions:\n- {PresetFolderName: 'Two'}\n"),
	"den.yaml":                        config("DisplayName: Den\nOverworld:\n  PresetFolderName: 'Dragon''s Den #1'\n"),
	"noversion.yaml":                  "DisplayName: World\n",
	"noname.yaml":                     config(""),
	"broken.yaml":                     "a: [",
	"Default.yaml":                    config("DisplayName: X"),
	"Upper.YAML":                      config("DisplayName: Upper\n"),
	"samename.yaml":                   config("DisplayName: both!"),
	"logo.png":                        "png",
	"de_de.json":                      "\uFEFF{}",
	"en_us.json":                      `{"biome.my_one.plains": "Plains"}`,
	"text.txt":                        "",
}

func TestPack(t *testing.T) {
	work := t.TempDir()
	for name, text := range input {
		path := filepath.Join(work, filepath.FromSlash(name))
		if err := os.MkdirAll(filepath.Dir(path), 0o755); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(path, []byte(text), 0o644); err != nil {
			t.Fatal(err)
		}
	}
	if runtime.GOOS != "windows" {
		if err := os.WriteFile(filepath.Join(work, "Con", "nul.bc"), nil, 0o644); err != nil {
			t.Fatal(err)
		}
	}

	for _, test := range []struct {
		args string // separated by |
		jar  string // the file that is made, or none
		says string // a part of the output
		has  string // files in the jar, separated by |
		meta string // name, authors
	}{
		{args: "One", jar: "my_one-1.2.jar", has: "resources/DimensionPresets/One/DimensionPresetConfig.ini|resources/DimensionPresets/One/Biomes/Plains.bc", meta: `"One" \ ą, Ann`},
		{args: "One|both.yaml|logo.png|en_us.json", jar: "my_one-1.2.jar", has: "resources/WorldPresets/both.yaml|logo.png|assets/my_one/lang/en_us.json", says: "both.yaml needs the preset Two"},
		{args: "both.yaml", jar: "both-1.2.jar", has: "resources/WorldPresets/both.yaml", says: "needs the preset One", meta: "Both, Unknown"},
		{args: "One|--name|My Pack|both.yaml|Two|--version=3.0", jar: "my_pack-3.0.jar", has: "resources/DimensionPresets/One/Biomes/Plains.bc|resources/DimensionPresets/Two/WorldConfig.ini|resources/WorldPresets/both.yaml", meta: "My Pack, Ann, Bob"},
		{args: "both.yaml|den.yaml|--name|Worlds|--version|1.0|--id|w2|--author|Me", jar: "w2-1.0.jar", has: "resources/WorldPresets/den.yaml", meta: "Worlds, Me"},
		{args: "Dragon's Den #1|den.yaml", jar: "den-1.2.jar", has: "resources/DimensionPresets/Dragon's Den #1/WorldConfig.ini"},
		{args: "4 Seasons", jar: "p4_seasons-0.3.jar"},
		{args: "Upper.YAML", jar: "upper-1.2.jar", has: "resources/WorldPresets/Upper.yaml"},
		{args: "One|de_de.json", jar: "my_one-1.2.jar", has: "assets/my_one/lang/de_de.json"},
		{args: "Void|--id|void_lands", jar: "void_lands-1.2.jar"},
		{args: "Latin", jar: "latin-1.2.jar", says: "not saved as UTF-8"},

		{args: "", says: "Usage"},
		{args: "One|Two", says: `Add --name "My Presets" and --version 1.0`},
		{args: "One|Two|--name|X y", says: "Add --version 1.0"},
		{args: "Void", says: "--id void_lands"},
		{args: "One|--id|bukkit", says: "a loader would refuse the jar"},
		{args: "NoVersion", says: "MajorVersion: 1\n  MinorVersion: 0"},
		{args: "BadVersion", says: "must be a whole number"},
		{args: "noversion.yaml", says: "MajorVersion: 1\n  MinorVersion: 0"},
		{args: "noname.yaml", says: "DisplayName"},
		{args: "broken.yaml", says: "not valid"},
		{args: "Two|SameId|--name|X|--version|1.0", says: "same RegistryName"},
		{args: "Two|Two|--name|X|--version|1.0", says: "same folder name"},
		{args: "both.yaml|samename.yaml|--name|X|--version|1.0", says: "same DisplayName"},
		{args: "NoConfig", says: "No DimensionPresetConfig.ini"},
		{args: "DefaultPreset", says: "belongs to OTG"},
		{args: "Default.yaml", says: "a WorldPreset of OTG"},
		{args: "One|--out|One/Biomes/new", says: "part of the preset"},
		{args: "text.txt", says: "Neither a preset folder"},
		{args: "logo.png", says: "no preset folder"},
		{args: "One|noversion.yaml|text.json", says: "MajorVersion"},
		{args: "Missing", says: "Not found"},
		{args: "One|--nope|x", says: "no option --nope"},
		{args: "One|--name", says: "needs a value"},
		{args: string(filepath.Separator), says: "Not a preset folder"},
	} {
		t.Run(test.args, func(t *testing.T) {
			var args []string
			if test.args != "" {
				args = strings.Split(test.args, "|")
			}
			output, jar := pack(t, work, args, test.jar)
			if !strings.Contains(output, test.says) {
				t.Errorf("%q is not in the output: %s", test.says, output)
			}
			if test.jar != "" {
				checkJar(t, jar, strings.TrimSuffix(test.jar, ".jar"), test.has, test.meta)
				if _, again := pack(t, work, args, test.jar); !bytes.Equal(jar, again) {
					t.Error("the second jar is different")
				}
			}
		})
	}
	if runtime.GOOS != "windows" {
		if output, _ := pack(t, work, []string{"Con"}, ""); !strings.Contains(output, `Windows cannot have the name "nul.bc"`) {
			t.Error(output)
		}
		// Inside the preset, as the only argument.
		pack(t, filepath.Join(work, "Two"), []string{"."}, "../two-1.2.jar")
	}

	// Dropped on the program in Windows: it asks for what is missing.
	packInWindow(t, work, []string{"One", "Two"}, "dropped-2.0.jar", "Dropped\n2.0\n\n", true)
	var help bytes.Buffer
	if code := execute([]string{"--help"}, nil, &help, nil, false); code != 0 || !strings.Contains(help.String(), "Usage") {
		t.Errorf("exit code %d: %s", code, &help)
	}
}

// pack runs the program and returns its output and the jar, which it deletes. Without a jar the program has to fail.
func pack(t *testing.T, folder string, args []string, jar string) (string, []byte) {
	t.Helper()
	return packInWindow(t, folder, args, jar, "", false)
}

func packInWindow(t *testing.T, folder string, args []string, jar, input string, window bool) (string, []byte) {
	t.Helper()
	t.Chdir(folder)
	var output bytes.Buffer
	code := execute(args, strings.NewReader(input), &output, &output, window)
	if jar == "" {
		if code != 1 {
			t.Errorf("exit code %d: %s", code, &output)
		}
		if jars, _ := filepath.Glob("*.jar"); len(jars) > 0 {
			t.Errorf("left %v", jars)
		}
		return output.String(), nil
	}
	content, err := os.ReadFile(jar)
	if code != 0 || err != nil {
		t.Fatalf("exit code %d, %v: %s", code, err, &output)
	}
	os.Remove(jar)
	return output.String(), content
}

func checkJar(t *testing.T, jar []byte, idAndVersion, has, meta string) {
	t.Helper()
	archive, err := zip.NewReader(bytes.NewReader(jar), int64(len(jar)))
	if err != nil {
		t.Fatal(err)
	}
	files := map[string]string{}
	for _, file := range archive.File {
		reader, err := file.Open()
		if err != nil {
			t.Fatal(err)
		}
		content, err := io.ReadAll(reader)
		if err != nil {
			t.Fatal(err)
		}
		files[file.Name] = string(content)
		if strings.Contains(file.Name, ".git") {
			t.Errorf("%s is in the jar", file.Name)
		}
	}
	for name := range strings.SplitSeq(has, "|") {
		if _, found := files[name]; name != "" && !found {
			t.Errorf("%s is not in the jar", name)
		}
	}

	id, version, _ := strings.Cut(idAndVersion, "-")
	var fabric struct {
		Id, Version, Name string
		Authors           []string
		Depends           map[string]string
	}
	if err := json.Unmarshal([]byte(files["fabric.mod.json"]), &fabric, json.MatchCaseInsensitiveNames(true)); err != nil {
		t.Fatal(err)
	}
	var paper struct {
		Name, Version, Main string
	}
	if err := yaml.Unmarshal([]byte(files["paper-plugin.yml"]), &paper); err != nil {
		t.Fatal(err)
	}
	neoForge := files["META-INF/neoforge.mods.toml"]
	if fabric.Id != id || paper.Name != id || !strings.Contains(neoForge, "modId = \""+id+"\"") {
		t.Errorf("wrong id: %s %s %s", fabric.Id, paper.Name, neoForge)
	}
	if fabric.Version != version || paper.Version != version || !strings.Contains(neoForge, "\nversion = \""+version+"\"") {
		t.Errorf("wrong version: %s %s %s", fabric.Version, paper.Version, neoForge)
	}
	if _, found := files[strings.ReplaceAll(paper.Main, ".", "/")+".class"]; !found || fabric.Depends["otg"] == "" {
		t.Errorf("incomplete metadata: %v %v", paper, fabric)
	}
	if found := fabric.Name + ", " + strings.Join(fabric.Authors, ", "); meta != "" && found != meta {
		t.Errorf("name and authors are %s", found)
	}
}
