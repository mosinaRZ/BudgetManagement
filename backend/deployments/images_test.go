package deployments_test

import (
	"os"
	"regexp"
	"testing"
)

// Third-party images must name an exact patch release that is still maintained.
// Minimum supported lines as of December 2026; raise them when a line reaches end of life.
var allowed = map[string]*regexp.Regexp{
	"golang": regexp.MustCompile(`^1\.(2[6-9]|[3-9]\d)\.\d+-alpine3\.(2[2-9]|[3-9]\d)$`),
	"alpine": regexp.MustCompile(`^3\.(2[2-9]|[3-9]\d)\.\d+$`),
	"caddy":  regexp.MustCompile(`^2\.\d+\.\d+-alpine$`),
	"mongo":  regexp.MustCompile(`^([89]|[1-9]\d)\.\d+\.\d+-[a-z]+$`),
}

var reference = regexp.MustCompile(`(?m)^\s*(?:FROM|image:)\s+([a-z0-9./_-]+):(\S+)`)

func TestImagesArePinnedToMaintainedReleases(t *testing.T) {
	seen := map[string]bool{}
	for _, file := range []string{
		"Dockerfile", "Mongo.Dockerfile", "Backup.Dockerfile",
		"docker-compose.yml", "docker-compose.dev.yml", "docker-compose.test.yml",
	} {
		content, err := os.ReadFile(file)
		if err != nil {
			t.Fatal(err)
		}
		for _, match := range reference.FindAllStringSubmatch(string(content), -1) {
			name, tag := match[1], match[2]
			if name == "cidna-mongo" || name == "cidna-backup" { // built here
				continue
			}
			rule, known := allowed[name]
			if !known {
				t.Errorf("%s: unreviewed image %s:%s", file, name, tag)
				continue
			}
			if !rule.MatchString(tag) {
				t.Errorf("%s: %s:%s is not an exact, maintained release", file, name, tag)
			}
			seen[name] = true
		}
	}
	for name := range allowed {
		if !seen[name] {
			t.Errorf("no reference to %s found", name)
		}
	}
}
