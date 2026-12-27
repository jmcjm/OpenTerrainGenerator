package main

import (
	"errors"
	"fmt"
	"io"
	"io/fs"
	"os"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"unicode/utf8"

	"go.yaml.in/yaml/v3"
)

const dimensionPresetConfig = "DimensionPresetConfig.ini"
const legacyConfig = "WorldConfig.ini"

// preset is a DimensionPreset folder or a WorldPreset file.
type preset struct {
	fileName                                string // of the folder or the YAML file
	configPath                              string
	displayName, author, description, major string
	minor                                   string
	namespace                               string            // of the biome ids, DimensionPresets only
	needs                                   []string          // the DimensionPresets a WorldPreset uses
	files                                   map[string]string // path in the jar: path on the disk
}

func (p preset) version() string { return p.major + "." + p.minor }

func readDimensionPreset(folder string, out io.Writer) (preset, error) {
	p := preset{fileName: filepath.Base(folder), files: map[string]string{}}
	if p.fileName == string(filepath.Separator) || p.fileName == filepath.VolumeName(folder) {
		return p, fmt.Errorf("Not a preset folder: %s", folder)
	}
	if strings.EqualFold(p.fileName, "DefaultPreset") {
		return p, errors.New("DefaultPreset belongs to BTE. Rename the folder and give the preset its own RegistryName.")
	}
	p.configPath = filepath.Join(folder, dimensionPresetConfig)
	if _, err := os.Stat(p.configPath); err != nil {
		p.configPath = filepath.Join(folder, legacyConfig)
		if _, err := os.Stat(p.configPath); err != nil {
			return p, fmt.Errorf("No %s in %s", dimensionPresetConfig, folder)
		}
	}
	text, err := readText(p.configPath, out)
	if err != nil {
		return p, err
	}
	settings := map[string]string{}
	// BTE also reads files in which lines end with a carriage return alone.
	for line := range strings.Lines(strings.ReplaceAll(text, "\r", "\n")) {
		line = strings.TrimSpace(line)
		if key, value, found := strings.Cut(line, ":"); found && !strings.HasPrefix(line, "#") && !strings.HasPrefix(line, "<") {
			settings[strings.ToLower(strings.TrimSpace(key))] = strings.TrimSpace(value)
		}
	}
	p.displayName, p.author, p.description = settings["displayname"], settings["author"], settings["description"]
	if p.displayName == "" {
		p.displayName = p.fileName
	}
	// ShortPresetName is the old name of RegistryName and wins in BTE too.
	registryName, found := settings["shortpresetname"]
	if !found {
		registryName = settings["registryname"]
	}
	if registryName == "" || strings.EqualFold(registryName, "default") {
		registryName = p.fileName
	}
	p.namespace = resourceName(registryName)
	switch p.namespace {
	case "", "minecraft", "otg_default":
		return p, fmt.Errorf("The RegistryName %q cannot be used for biome ids. Change RegistryName in %s.", registryName, p.configPath)
	}
	if err := p.setVersion(settings["majorversion"], settings["minorversion"]); err != nil {
		return p, err
	}
	return p, p.collect(folder)
}

func readWorldPreset(file string, out io.Writer) (preset, error) {
	// BTE only reads files with the ending in lower case.
	name, extension := filepath.Base(file), filepath.Ext(file)
	p := preset{fileName: strings.TrimSuffix(name, extension) + strings.ToLower(extension), configPath: file}
	p.files = map[string]string{"resources/WorldPresets/" + p.fileName: file}
	// The picture for the editor. Not beside the YAML in the jar: OTG up to 0.10 takes every file there for a WorldPreset.
	banner := strings.TrimSuffix(file, extension) + ".banner.png"
	if info, err := os.Stat(banner); err == nil && info.Mode().IsRegular() {
		p.files["resources/WorldPresets/banners/"+strings.TrimSuffix(name, extension)+".png"] = banner
	}
	if strings.EqualFold(p.fileName, "Default.yaml") || strings.EqualFold(p.fileName, "Example 4.yaml") {
		return p, fmt.Errorf("%s is the name of a WorldPreset of BTE. Rename the file: %s", p.fileName, file)
	}
	text, err := readText(file, out)
	if err != nil {
		return p, err
	}
	var document yaml.Node
	if err := yaml.Unmarshal([]byte(text), &document); err != nil {
		return p, fmt.Errorf("%s is not valid: %w", file, err)
	}
	if len(document.Content) == 0 || document.Content[0].Kind != yaml.MappingNode {
		return p, fmt.Errorf("%s is not a WorldPreset.", file)
	}
	root := document.Content[0]
	p.displayName, p.description = value(root, "DisplayName"), value(root, "Description")
	if p.displayName == "" {
		return p, fmt.Errorf("BTE skips a WorldPreset without a name. Add this line to %s:\n  DisplayName: \"My World\"", file)
	}
	p.needs = presetFolderNames(root)
	return p, p.setVersion(value(root, "MajorVersion"), value(root, "MinorVersion"))
}

func value(mapping *yaml.Node, key string) string {
	for i := 0; i+1 < len(mapping.Content); i += 2 {
		if node := mapping.Content[i+1]; mapping.Content[i].Value == key && node.Kind == yaml.ScalarNode && node.Tag != "!!null" {
			return strings.TrimSpace(node.Value)
		}
	}
	return ""
}

func presetFolderNames(node *yaml.Node) []string {
	var names []string
	if node.Kind == yaml.MappingNode {
		if name := value(node, "PresetFolderName"); name != "" {
			names = append(names, name)
		}
	}
	for _, child := range node.Content {
		names = append(names, presetFolderNames(child)...)
	}
	return names
}

func (p *preset) setVersion(major, minor string) error {
	if major == "" && minor == "" {
		return fmt.Errorf("%s has no version, so BTE could never update it. Add these lines to %s:\n  MajorVersion: 1\n  MinorVersion: 0", p.fileName, p.configPath)
	}
	for _, part := range []struct {
		name, value string
		target      *string
	}{{"MajorVersion", major, &p.major}, {"MinorVersion", minor, &p.minor}} {
		number, err := strconv.ParseInt("0"+part.value, 10, 32)
		if err != nil {
			return fmt.Errorf("%s must be a whole number, but is %q in %s", part.name, part.value, p.configPath)
		}
		*part.target = strconv.FormatInt(number, 10)
	}
	return nil
}

func (p *preset) collect(folder string) error {
	// The folder itself may be a link.
	root, err := filepath.EvalSymlinks(folder)
	if err != nil {
		return err
	}
	return filepath.WalkDir(root, func(path string, entry fs.DirEntry, err error) error {
		if err != nil || path == root {
			return err
		}
		if name := strings.ToLower(entry.Name()); strings.HasPrefix(name, ".") || name == "thumbs.db" || name == "desktop.ini" {
			if entry.IsDir() {
				return filepath.SkipDir
			}
			return nil
		}
		if entry.IsDir() {
			return nil
		}
		if info, err := os.Stat(path); err != nil {
			return err
		} else if info.IsDir() {
			return fmt.Errorf("%s is a link to a folder. Put the folder itself there.", path)
		} else if err := checkSize(path, info.Size(), maxFileBytes); err != nil {
			return err
		}
		relative, err := filepath.Rel(root, path)
		if err != nil {
			return err
		}
		// Checked before the separators change: elsewhere than on Windows a name can contain a backslash.
		for _, name := range strings.Split(relative, string(filepath.Separator)) {
			if err := checkFileName(name, path); err != nil {
				return err
			}
		}
		p.files["resources/DimensionPresets/"+p.fileName+"/"+filepath.ToSlash(relative)] = path
		return nil
	})
}

var unsafeName = regexp.MustCompile(`(?is)^(.*[. ]|.*[<>:"/\\|?*\x00-\x1f].*|(con|prn|aux|nul|com\d|lpt\d)(\..*)?)$`)

// checkFileName refuses names Windows cannot have, or whose end it drops. BTE refuses a jar with one of them.
func checkFileName(name, path string) error {
	if !utf8.ValidString(name) {
		return fmt.Errorf("The name of this file is not UTF-8, rename it: %q", path)
	}
	if unsafeName.MatchString(name) {
		return fmt.Errorf("Windows cannot have the name %q, rename it: %s", name, path)
	}
	return nil
}

// maxConfigBytes is for configs and language files. BTE skips a jar with a larger config.
const maxConfigBytes = 1 << 20

// maxFileBytes is far above any file of a real preset.
const maxFileBytes = 512 << 20

func checkSize(path string, size, limit int64) error {
	if size > limit {
		return fmt.Errorf("%s is larger than %d MB and cannot be packed.", path, limit>>20)
	}
	return nil
}

func readSmallFile(path string) ([]byte, error) {
	info, err := os.Stat(path)
	if err == nil {
		err = checkSize(path, info.Size(), maxConfigBytes)
	}
	if err != nil {
		return nil, err
	}
	return os.ReadFile(path)
}

// readText reads a config as BTE does, which takes every file for UTF-8.
func readText(file string, out io.Writer) (string, error) {
	content, err := readSmallFile(file)
	if err != nil {
		return "", err
	}
	if !utf8.Valid(content) {
		fmt.Fprintf(out, "Note: %s is not saved as UTF-8, so letters such as ü are lost. Save it as UTF-8 and pack again.\n", file)
	}
	return strings.ToValidUTF8(string(content), "\uFFFD"), nil
}

var notInWorldType = regexp.MustCompile(`[^a-z0-9_.-]+`)
var underscores = regexp.MustCompile(`_+`)

// worldType makes the id of the world type from the DisplayName of a WorldPreset, as DimensionNameUtils.worldTypeId does.
func worldType(displayName string) string {
	id := underscores.ReplaceAllString(notInWorldType.ReplaceAllString(strings.ToLower(displayName), "_"), "_")
	return strings.TrimSuffix(strings.TrimPrefix(id, "_"), "_")
}

var camelCase = regexp.MustCompile(`([a-z])([A-Z])`)
var notInResourceName = regexp.MustCompile(`[^a-z0-9_\-/.]`)

// resourceName makes the namespace of the biome ids from a RegistryName, as BTEBiomeResourceLocation.stringToPath does.
func resourceName(name string) string {
	name = strings.ToLower(camelCase.ReplaceAllString(name, "${1}_${2}"))
	name = strings.NewReplacer(" ", "_", "+", "plus").Replace(name)
	return notInResourceName.ReplaceAllString(name, "")
}
