package entity

import (
	"testing"
	"time"
)

func TestAgeGroup(t *testing.T) {
	now := time.Date(2027, 1, 1, 0, 0, 0, 0, time.UTC)
	for birth, want := range map[string]string{
		"": "unknown", "2030-01-01": "unknown", "2009-01-02": "under_18",
		"2009-01-01": "18_24", "2002-01-01": "25_34", "1970-05-05": "45_plus",
	} {
		if got := AgeGroup(birth, now); got != want {
			t.Errorf("AgeGroup(%q) = %s; want %s", birth, got, want)
		}
	}
}

func TestBirthRangeAgreesWithAgeGroup(t *testing.T) {
	now := time.Date(2027, 1, 1, 0, 0, 0, 0, time.UTC)
	for _, group := range []string{"under_18", "18_24", "25_34", "35_44", "45_plus"} {
		after, upTo, _ := BirthRange(group, now)
		first, _ := time.Parse("2006-01-02", after)
		for _, birth := range []string{first.AddDate(0, 0, 1).Format("2006-01-02"), upTo} {
			if got := AgeGroup(birth, now); got != group {
				t.Errorf("AgeGroup(%s) = %s; want %s", birth, got, group)
			}
		}
	}
}
