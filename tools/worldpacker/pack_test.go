package main

import (
	"archive/zip"
	"bytes"
	"embed"
	"encoding/json/v2"
	"io"
	"maps"
	"os"
	"path"
	"path/filepath"
	"runtime"
	"slices"
	"strings"
	"testing"

	"go.yaml.in/yaml/v3"
)

//go:embed testdata
var testdata embed.FS

// cases are shared with PresetPackerTest, the test of the packer in the in-game editor.
type cases struct {
	Files             map[string]string `json:"files"`
	Latin1Files       map[string]string `json:"latin1Files"`
	FilesNotOnWindows map[string]string `json:"filesNotOnWindows"`
	Cases             []struct {
		Inputs       []string          `json:"inputs"`
		Options      map[string]string `json:"options"`
		Jar          string            `json:"jar"`
		Has          []string          `json:"has"`
		Name         string            `json:"name"`
		Author       string            `json:"author"`
		Missing      []string          `json:"missing"`
		Golden       bool              `json:"golden"`
		Says         string            `json:"says"`
		NotOnWindows bool              `json:"notOnWindows"`
	} `json:"cases"`
}

func TestSharedCases(t *testing.T) {
	shared, work := prepare(t)
	for _, test := range shared.Cases {
		if test.NotOnWindows && runtime.GOOS == "windows" {
			continue
		}
		args := slices.Clone(test.Inputs)
		for _, name := range slices.Sorted(maps.Keys(test.Options)) {
			args = append(args, "--"+name, test.Options[name])
		}
		t.Run(strings.Join(args, " "), func(t *testing.T) {
			output, jar := pack(t, work, args, test.Jar)
			if !strings.Contains(output, test.Says) {
				t.Errorf("%q is not in the output: %s", test.Says, output)
			}
			if test.Jar == "" {
				return
			}
			for _, name := range test.Missing {
				if !strings.Contains(output, "needs the preset "+name+",") {
					t.Errorf("no note about %s: %s", name, output)
				}
			}
			files := checkJar(t, jar, strings.TrimSuffix(test.Jar, ".jar"), test.Has, test.Name, test.Author)
			if test.Golden {
				checkGolden(t, files)
			}
			if _, again := pack(t, work, args, test.Jar); !bytes.Equal(jar, again) {
				t.Error("the second jar is different")
			}
		})
	}
}

// checkGolden compares the files for the loaders, which have to be the same in both packers.
func checkGolden(t *testing.T, files map[string]string) {
	t.Helper()
	golden, err := testdata.ReadDir("testdata/golden")
	if err != nil {
		t.Fatal(err)
	}
	for _, file := range golden {
		expected, err := testdata.ReadFile("testdata/golden/" + file.Name())
		if err != nil {
			t.Fatal(err)
		}
		found := false
		for name, content := range files {
			if path.Base(name) == file.Name() {
				found = true
				if content != string(expected) {
					t.Errorf("%s differs from testdata/golden:\n%s", name, content)
				}
			}
		}
		if !found {
			t.Errorf("%s is not in the jar", file.Name())
		}
	}
}

func TestCommandLine(t *testing.T) {
	_, work := prepare(t)
	for _, test := range []struct {
		args []string
		jar  string // the file that is made, or none
		says string // a part of the output
	}{
		{args: nil, says: "Usage"},
		{args: []string{"One", "--name", "My Pack", "Two", "--version=3.0"}, jar: "my_pack-3.0.jar"},
		{args: []string{"Latin"}, jar: "latin-1.2.jar", says: "not saved as UTF-8"},
		{args: []string{"One", "--out", "One/Biomes/new"}, says: "part of the preset"},
		{args: []string{"NoConfig/readme.txt"}, says: "Neither a preset folder"},
		{args: []string{"logo.png"}, says: "no preset folder"},
		{args: []string{"Missing"}, says: "Not found"},
		{args: []string{"One", "--nope", "x"}, says: "no option --nope"},
		{args: []string{"One", "--name"}, says: "needs a value"},
		{args: []string{string(filepath.Separator)}, says: "Not a preset folder"},
	} {
		t.Run(strings.Join(test.args, " "), func(t *testing.T) {
			if output, _ := pack(t, work, test.args, test.jar); !strings.Contains(output, test.says) {
				t.Errorf("%q is not in the output: %s", test.says, output)
			}
		})
	}
	// Inside the preset, as the only argument.
	pack(t, filepath.Join(work, "Two"), []string{"."}, "../two-1.2.jar")

	// Dropped on the program in Windows: it asks for what is missing.
	packInWindow(t, work, []string{"One", "Two"}, "dropped-2.0.jar", "Dropped\n2.0\n\n", true)
	var help bytes.Buffer
	if code := execute([]string{"--help"}, nil, &help, nil, false); code != 0 || !strings.Contains(help.String(), "Usage") {
		t.Errorf("exit code %d: %s", code, &help)
	}
}

// prepare reads the shared cases and writes their files into a new folder.
func prepare(t *testing.T) (cases, string) {
	t.Helper()
	content, err := testdata.ReadFile("testdata/cases.json")
	if err != nil {
		t.Fatal(err)
	}
	var shared cases
	if err := json.Unmarshal(content, &shared); err != nil {
		t.Fatal(err)
	}
	work := t.TempDir()
	write := func(name string, content []byte) {
		file := filepath.Join(work, filepath.FromSlash(name))
		if err := os.MkdirAll(filepath.Dir(file), 0o755); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(file, content, 0o644); err != nil {
			t.Fatal(err)
		}
	}
	for name, text := range shared.Files {
		write(name, []byte(text))
	}
	for name, text := range shared.Latin1Files {
		var content []byte
		for _, letter := range text {
			content = append(content, byte(letter))
		}
		write(name, content)
	}
	if runtime.GOOS != "windows" {
		for name, text := range shared.FilesNotOnWindows {
			write(name, []byte(text))
		}
	}
	return shared, work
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

// checkJar returns the files in the jar. An empty name or author is not checked.
func checkJar(t *testing.T, jar []byte, idAndVersion string, has []string, displayName, author string) map[string]string {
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
		if strings.Contains(file.Name, ".git") || strings.Contains(file.Name, "Thumbs.db") {
			t.Errorf("%s is in the jar", file.Name)
		}
	}
	for _, name := range has {
		if _, found := files[name]; !found {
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
	if displayName != "" && fabric.Name != displayName || author != "" && fabric.Authors[0] != author {
		t.Errorf("name and author are %s and %s", fabric.Name, fabric.Authors[0])
	}
	return files
}
