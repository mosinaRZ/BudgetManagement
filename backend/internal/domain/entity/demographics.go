package entity

import "time"

// AgeGroupKeys are the age buckets of the admin console, youngest first.
var AgeGroupKeys = []string{"under_18", "18_24", "25_34", "35_44", "45_plus", "unknown"}

// AgeGroup maps a YYYY-MM-DD birth date to its bucket. Missing or impossible dates are "unknown".
func AgeGroup(birthDate string, now time.Time) string {
	born, err := time.Parse("2006-01-02", birthDate)
	if err != nil || born.After(now) {
		return "unknown"
	}
	age := now.Year() - born.Year()
	if now.Month() < born.Month() || (now.Month() == born.Month() && now.Day() < born.Day()) {
		age--
	}
	switch {
	case age > 120:
		return "unknown"
	case age < 18:
		return "under_18"
	case age < 25:
		return "18_24"
	case age < 35:
		return "25_34"
	case age < 45:
		return "35_44"
	default:
		return "45_plus"
	}
}

// BirthRange returns the birth dates of an age group as (after, upTo], in YYYY-MM-DD, which
// sorts like a date. "unknown" and other keys have no range.
func BirthRange(group string, now time.Time) (after, upTo string, ok bool) {
	ages := map[string][2]int{"under_18": {0, 18}, "18_24": {18, 25}, "25_34": {25, 35}, "35_44": {35, 45}, "45_plus": {45, 121}}
	a, ok := ages[group]
	if !ok {
		return "", "", false
	}
	day := func(years int) string { return now.AddDate(-years, 0, 0).Format("2006-01-02") }
	return day(a[1]), day(a[0]), true
}
