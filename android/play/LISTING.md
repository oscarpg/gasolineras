# Google Play listing and forms

Texts and answers to copy into Play Console. Keep them in sync with the app (features, services it
calls) and with the privacy policy (`public/privacy.html`, published at
<https://oscarpg.github.io/gasolineras/privacy.html>).

## Store listing

Default language: Spanish (es-ES). Translation: English (en-US). Category: Maps & Navigation.
Contact: the developer account's e-mail; website <https://oscarpg.github.io/gasolineras/>.

### Spanish (es-ES)

**App name** (max. 30): Gasolineras: precios y rutas

**Short description** (max. 80):
Las gasolineras más baratas cerca de ti y en tu ruta, con datos del Ministerio

**Full description** (max. 4000):

```text
Encuentra la gasolinera que de verdad te sale más barata, cerca de ti o en el camino.

Gasolineras usa los precios que publica el Ministerio para la Transición Ecológica para todas las estaciones de España y te los enseña en un mapa con colores: verde, la más barata; rojo, la más cara.

• Mapa y lista ordenable por precio por litro, distancia o coste total
• Ruta: indica origen y destino y verás las gasolineras que te pillan de camino y cuánto te desvías
• Coste real: añade tu coche (depósito y consumo) y la app suma lo que gastas en ir a repostar
• Descuentos por marca y filtros por marca y por antigüedad del precio
• Favoritas y gráfico de precios de los últimos 7 días
• «Cómo llegar» con tu app de mapas favorita
• Widgets: la más barata, o las 3 más baratas
• Funciona sin conexión con los precios del día guardados
• Sin registro, sin publicidad y sin seguimiento
• En español e inglés

Aviso: Gasolineras es una app independiente. No está afiliada al Gobierno de España ni al Ministerio, ni cuenta con su aval. Los precios proceden de los datos abiertos publicados en geoportalgasolineras.es y pueden no coincidir con los del surtidor. Los logotipos son marcas de sus propietarios y solo se usan para identificar cada estación.
```

### English (en-US)

**App name** (max. 30): Gasolineras: prices & routes

**Short description** (max. 80):
The cheapest petrol stations near you and on your route, from Ministry data

**Full description** (max. 4000):

```text
Find the petrol station that really costs you least, near you or on your way.

Gasolineras uses the prices published by the Spanish Ministry for the Ecological Transition for every station in Spain and shows them on a colour-coded map: green is the cheapest, red the most expensive.

• Map and list sorted by price per litre, distance or total cost
• Route: enter a start and a destination to see the stations on your way and how far you detour
• Real cost: add your car (tank and consumption) and the app adds what driving to the station costs
• Brand discounts, and filters by brand and by price age
• Favourites and a 7-day price chart
• "Directions" in your favourite maps app
• Widgets: the cheapest station, or the 3 cheapest
• Works offline with the day's saved prices
• No sign-up, no ads, no tracking
• In Spanish and English

Notice: Gasolineras is an independent app. It is not affiliated with or endorsed by the Spanish government or the Ministry. Prices come from the open data published at geoportalgasolineras.es and may differ from those at the pump. Logos are trademarks of their owners and are used only to identify each station.
```

### Graphics

Ready in `android/play/graphics/` (rendered by `render.mjs`, see its header):

- `icon-512.png`: app icon 512×512.
- `feature-graphic-es.png`, `feature-graphic-en.png`: feature graphic 1024×500 per language.
- `screenshots/<lang>/`: phone screenshots 1080×1920 with a caption, from raw captures named
  `01-map`, `02-detail`, `03-route`, `04-list`, `05-settings` (taken with
  `android/scripts/store-screenshots.sh` on an emulator, or by hand on a phone).

## App content forms

- **Privacy policy:** <https://oscarpg.github.io/gasolineras/privacy.html>
- **Ads:** no ads.
- **App access:** all functionality available without special access (no login).
- **Target audience:** 18 and over; not designed for children.
- **Content rating (IARC):** utility app; no violence, sexual content, gambling or user-generated
  content; users cannot interact or share their location with other users; no purchases (until
  Premium).
- **News app:** no. **Health app:** no. **Financial features:** none.
- **Government apps:** not a government app; the store description and the About screen state that
  it is not affiliated with the government and link to the data source.

### Data safety

| Question                                 | Answer                                                                                                                                                                                  |
| ---------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Does the app collect or share user data? | Yes                                                                                                                                                                                     |
| Data types                               | Location → approximate location and precise location                                                                                                                                    |
| Collected / shared                       | Collected: yes (sent off the device to answer requests). Shared: no — sending data to a service provider that processes it on the app's behalf is not "sharing" under Play's definition |
| Processed ephemerally?                   | Yes (no server of ours stores it)                                                                                                                                                       |
| Required or optional?                    | Optional (the user can deny the location permission and search by address)                                                                                                              |
| Purpose                                  | App functionality                                                                                                                                                                       |
| Encrypted in transit?                    | Yes (HTTPS only, `usesCleartextTraffic="false"`)                                                                                                                                        |
| Can users request deletion?              | No account and nothing stored off the device: answer per Console wording ("data is not retained" / deleted on uninstall)                                                                |
| Address searches                         | The typed text goes to the geocoder only to answer the request and is not stored; no separate data type beyond location                                                                 |
