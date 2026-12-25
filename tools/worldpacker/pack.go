package main

import (
	"archive/zip"
	"bytes"
	"encoding/json/jsontext"
	"encoding/json/v2"
	"errors"
	"fmt"
	"io"
	"maps"
	"os"
	"path/filepath"
	"regexp"
	"slices"
	"strconv"
	"strings"
	"time"
)

func run(opts options, out io.Writer) error {
	var dimensions, worlds []preset
	var logo string
	languages := map[string]string{}
	for _, input := range opts.inputs {
		path, err := filepath.Abs(input)
		if err != nil {
			return err
		}
		info, err := os.Stat(path)
		if err != nil {
			return fmt.Errorf("Not found: %s", path)
		}
		extension := strings.ToLower(filepath.Ext(path))
		switch {
		case info.IsDir():
			p, err := readDimensionPreset(path, out)
			if err == nil {
				err = checkFileName(p.fileName, path)
			}
			if err != nil {
				return err
			}
			dimensions = append(dimensions, p)
		case extension == ".yaml" || extension == ".yml":
			p, err := readWorldPreset(path, out)
			if err == nil {
				err = checkFileName(p.fileName, path)
			}
			if err != nil {
				return err
			}
			worlds = append(worlds, p)
		case extension == ".png" && logo == "":
			if err := checkSize(path, info.Size(), maxFileBytes); err != nil {
				return err
			}
			logo = path
		case extension == ".png":
			return fmt.Errorf("There can be only one logo: %s and %s", logo, path)
		case extension == ".json":
			name := strings.ToLower(filepath.Base(path))
			if languages[name] != "" {
				return fmt.Errorf("There can be only one %s: %s and %s", name, languages[name], path)
			}
			if err := checkLanguageFile(path); err != nil {
				return err
			}
			languages[name] = path
		default:
			return fmt.Errorf("Neither a preset folder nor a .yaml, .png or .json file: %s", path)
		}
	}
	if len(dimensions)+len(worlds) == 0 {
		return errors.New("There is no preset folder and no WorldPreset file among the files.")
	}
	if err := checkTogether(dimensions, worlds); err != nil {
		return err
	}
	jar, err := describe(&opts, dimensions, worlds)
	if err != nil {
		return err
	}

	files := map[string]string{}
	for _, p := range slices.Concat(dimensions, worlds) {
		maps.Copy(files, p.files)
	}
	for name, path := range languages {
		files["assets/"+jar.id+"/lang/"+name] = path
	}
	if logo != "" {
		files["logo.png"] = logo
		jar.logo = "logo.png"
	}
	target, err := targetFile(opts, jar, dimensions)
	if err != nil {
		return err
	}
	content, err := build(jar, files)
	if err != nil {
		return err
	}
	if err := os.WriteFile(target, content, 0o644); err != nil {
		return err
	}
	fmt.Fprintf(out, "Packed %s %s (%d files) into %s\n", jar.name, jar.version, len(files), target)
	for _, world := range worlds {
		for _, name := range slices.Compact(slices.Sorted(slices.Values(world.needs))) {
			if name != "DefaultPreset" && !slices.ContainsFunc(dimensions, func(p preset) bool { return p.fileName == name }) {
				fmt.Fprintf(out, "Note: %s needs the preset %s, which is not in this jar. Players have to install it too.\n", world.fileName, name)
			}
		}
	}
	return nil
}

// byteOrderMark is what some editors on Windows put in front of a text. Not every reader of a language file skips it.
var byteOrderMark = []byte("\uFEFF")

func checkLanguageFile(path string) error {
	content, err := readSmallFile(path)
	if err != nil {
		return err
	}
	// Minecraft takes the last of two texts with the same key, and refuses the whole file for a null.
	var texts map[string]any
	err = json.Unmarshal(bytes.TrimPrefix(content, byteOrderMark), &texts, jsontext.AllowDuplicateNames(true))
	if err != nil {
		return fmt.Errorf("%s is not a language file: %w", path, err)
	}
	for key, text := range texts {
		if _, isText := text.(string); !isText {
			return fmt.Errorf("%s is not a language file: %q has no text", path, key)
		}
	}
	if texts == nil {
		return fmt.Errorf("%s is not a language file", path)
	}
	return nil
}

func checkTogether(dimensions, worlds []preset) error {
	for _, group := range []struct {
		what    string
		presets []preset
		key     func(preset) string
	}{
		{"folder name", dimensions, func(p preset) string { return p.fileName }},
		{"RegistryName", dimensions, func(p preset) string { return p.namespace }},
		{"file name", worlds, func(p preset) string { return p.fileName }},
		{"DisplayName", worlds, func(p preset) string { return worldType(p.displayName) }},
	} {
		seen := map[string]string{}
		for _, p := range group.presets {
			key := strings.ToLower(group.key(p))
			if other, found := seen[key]; found {
				return fmt.Errorf("Two presets have the same %s, OTG would load only one: %s and %s", group.what, other, p.configPath)
			}
			seen[key] = p.configPath
		}
	}
	return nil
}

var versionPattern = regexp.MustCompile(`^\d+(\.\d+){1,2}$`)
var notInId = regexp.MustCompile(`[^a-z0-9_]`)

// describe finds the metadata of the jar: in the only preset, or else in the options.
func describe(opts *options, dimensions, worlds []preset) (metadata, error) {
	jar := metadata{name: strings.TrimSpace(opts.name), version: strings.TrimSpace(opts.version), author: strings.TrimSpace(opts.author)}
	id, idAdvice := strings.TrimSpace(opts.id), "Choose another one with --id."
	var only *preset
	if len(dimensions) == 1 {
		only = &dimensions[0]
	} else if len(dimensions) == 0 && len(worlds) == 1 {
		only = &worlds[0]
	}
	if only != nil {
		jar.name, jar.version = or(jar.name, only.displayName), or(jar.version, only.version())
		jar.description = only.description
		if id == "" {
			id = or(only.namespace, only.displayName)
		}
	} else {
		var missing []string
		for _, option := range []struct {
			value                   *string
			name, question, example string
		}{{&jar.name, "--name", "Name of the jar in the mod list: ", `"My Presets"`}, {&jar.version, "--version", "Version of the jar, for example 1.0: ", "1.0"}} {
			if *option.value == "" && opts.ask != nil {
				*option.value = opts.ask(option.question)
			}
			if *option.value == "" {
				missing = append(missing, option.name+" "+option.example)
			}
		}
		if len(missing) > 0 {
			return jar, fmt.Errorf("The jar gets more than one preset, so you have to say what it is called. Add %s", strings.Join(missing, " and "))
		}
		id = or(id, jar.name)
	}
	// Fabric reads each number as an int.
	tooLarge := func(number string) bool { _, err := strconv.ParseInt(number, 10, 32); return err != nil }
	if !versionPattern.MatchString(jar.version) || slices.ContainsFunc(strings.Split(jar.version, "."), tooLarge) {
		return jar, fmt.Errorf("The version of the jar has to look like 1.0 or 1.0.2, without a number above 2147483647, but is %q", jar.version)
	}
	if jar.author == "" {
		var authors []string
		for _, p := range dimensions {
			if p.author != "" && !slices.Contains(authors, p.author) {
				authors = append(authors, p.author)
			}
		}
		jar.author = or(strings.Join(authors, ", "), "Unknown")
	}
	if jar.description == "" {
		var names []string
		for _, p := range slices.Concat(dimensions, worlds) {
			names = append(names, p.displayName)
		}
		jar.description = "Presets for OpenTerrainGenerator: " + strings.Join(names, ", ")
	}

	// The strictest of the three loaders wants a letter first, then letters, digits and underscores.
	jar.id = notInId.ReplaceAllString(resourceName(id), "_")
	if jar.id != "" && (jar.id[0] < 'a' || jar.id[0] > 'z') {
		jar.id = "p" + jar.id
	}
	if len(jar.id) < 2 || len(jar.id) > 64 {
		return jar, fmt.Errorf("%q does not give an id of 2 to 64 letters, digits and underscores. %s", id, idAdvice)
	}
	if slices.Contains(reservedIds, jar.id) {
		return jar, fmt.Errorf("The id %q is a word of Java, Minecraft or a loader, and a loader would refuse the jar. %s For example: --id %s_lands", jar.id, idAdvice, jar.id)
	}
	return jar, nil
}

func or(value, fallback string) string {
	if value != "" {
		return value
	}
	return fallback
}

// targetFile returns where the jar goes. Inside a preset it would become a part of the next jar.
func targetFile(opts options, jar metadata, dimensions []preset) (string, error) {
	first, err := filepath.Abs(opts.inputs[0])
	if err != nil {
		return "", err
	}
	out, err := filepath.Abs(or(opts.out, filepath.Dir(first)))
	if err != nil {
		return "", err
	}
	for _, p := range dimensions {
		relative, err := filepath.Rel(realPath(filepath.Dir(p.configPath)), realPath(out))
		if err == nil && relative != ".." && !strings.HasPrefix(relative, ".."+string(filepath.Separator)) {
			return "", fmt.Errorf("The jar would become a part of the preset %s. Choose a folder outside of it with --out.", p.fileName)
		}
	}
	return filepath.Join(out, jar.id+"-"+jar.version+".jar"), os.MkdirAll(out, 0o755)
}

// realPath resolves the links of a path that may not exist yet.
func realPath(path string) string {
	if resolved, err := filepath.EvalSymlinks(path); err == nil {
		return resolved
	}
	if parent := filepath.Dir(path); parent != path {
		return filepath.Join(realPath(parent), filepath.Base(path))
	}
	return path
}

func build(jar metadata, files map[string]string) ([]byte, error) {
	var content bytes.Buffer
	archive := zip.NewWriter(&content)
	write := func(name string, data []byte) error {
		// Always the same time, so the same presets give the same jar.
		entry, err := archive.CreateHeader(&zip.FileHeader{Name: name, Method: zip.Deflate, Modified: time.Date(2000, 1, 1, 0, 0, 0, 0, time.UTC)})
		if err == nil {
			_, err = entry.Write(data)
		}
		return err
	}
	loaderFiles, err := jar.loaderFiles()
	if err != nil {
		return nil, err
	}
	for _, file := range loaderFiles {
		if err := write(file.name, file.content); err != nil {
			return nil, err
		}
	}
	for _, name := range slices.Sorted(maps.Keys(files)) {
		data, err := os.ReadFile(files[name])
		if strings.HasPrefix(name, "assets/") {
			data = bytes.TrimPrefix(data, byteOrderMark)
		}
		if err == nil {
			err = write(name, data)
		}
		if err != nil {
			return nil, err
		}
	}
	if err := archive.Close(); err != nil {
		return nil, err
	}
	return content.Bytes(), nil
}
