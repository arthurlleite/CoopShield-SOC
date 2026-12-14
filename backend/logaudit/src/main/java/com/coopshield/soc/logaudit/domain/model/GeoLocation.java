package com.coopshield.soc.logaudit.domain.model;

/**
 * Geolocalizacao aproximada de um endereco ({@code source.geo.*} no ECS).
 * {@code latitude}/{@code longitude} podem ser nulos quando a fonte so informa
 * pais/cidade.
 */
public record GeoLocation(String countryIso, String city, Double latitude, Double longitude) {

    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean hasCoordinates() {
        return latitude != null && longitude != null;
    }

    public String label() {
        if (city == null && countryIso == null) {
            return "desconhecida";
        }
        if (city == null) {
            return countryIso;
        }
        return countryIso == null ? city : city + "/" + countryIso;
    }
}
