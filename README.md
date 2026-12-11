# SinchAI

SinchAI is an internship prototype for irrigation water management, developed under the guidance of the Maharashtra Remote Sensing Applications Centre (MRSAC). The application demonstrates release planning and GIS visualization in the context of the Gosikhurd Irrigation Project in Maharashtra.

## What the application does

- WRD officers set seasonal entitlements, review Water User Association (WUA) requests, and record approved quantities.
- The seasonal planner uses eligible approved demand and available reservoir water to generate a plan of up to 12 weeks. WRD can edit a weekly amount; later weeks are rebalanced within the remaining demand, water budget, and weekly caps. If there is not enough capacity, the plan shows unmet demand.
- WRD staff review a cycle, record actual releases, and close the cycle. WUA users can view their association's requests, entitlements, and release schedule.
- The map links WUA boundaries with application records by WUA code. With compatible GIS layers, the animation traces the selected route through the canal network. It is a visual simulation of the release path.
- Ask SinchAI answers supported water-data questions using predefined, read-only database lookups. Each WUA summary is scoped to the signed-in association. Unsupported questions receive a message directing users to supported questions; free-form project answers are not provided.

## Technology

Java 21, Jakarta Servlet 6, JSP, PostgreSQL, JDBC, Maven, Tomcat 10.1, and the ArcGIS Maps SDK for JavaScript.

## Build and run

1. Install Java 21 or newer, Maven, PostgreSQL, and Tomcat 10.1.
2. Create or obtain an authorized PostgreSQL database with the application schema and non-confidential demo records. This repository does not include a database dump, schema, or production records. Obtain the required schema through an authorized project source; do not commit database backups or confidential records.
3. Set the database connection and optional GIS configuration in the environment that launches Tomcat. Example in PowerShell:

   ```powershell
   $env:GIS_DB_URL = 'jdbc:postgresql://localhost:5432/sinchai_demo'
   $env:GIS_DB_USER = '<local database username>'
   $env:GIS_DB_PASSWORD = '<local database password>'
   $env:GIS_MAP_SERVICE_URL = '<authorized ArcGIS MapServer URL>'
   ```

   These values must match your local database and an ArcGIS service you are authorized to use. Supply them locally and keep them out of source control. The application reads database settings from environment variables; `GIS_DB_USER` defaults to `postgres` for a local demo.
4. Run `mvn clean package`, deploy `target/gis-web.war` to Tomcat, and open `http://localhost:8080/gis-web/`.

The GIS service must expose the project-compatible layer IDs and fields used in `src/main/webapp/js/map.js`. Reference layers and access permissions are supplied separately by an authorized data owner. The map reports missing GIS configuration if no service URL is set.

## Suggested demo workflow

Sign in as WRD, set an entitlement, submit a request using a WUA account, then approve it as WRD. Generate and save a seasonal plan, edit a weekly amount to show later weeks rebalancing, open a weekly cycle, and compare scheduled and actual releases. Play the matching canal route on the WRD map. Sign in as the WUA to show its own schedule and release records. Generate another seasonal plan with approved demand above available water to demonstrate unmet demand.
## Repository layout

- `src/main/java/com/gis/` contains application controllers, data access, scheduling, and reservoir simulation.
- `src/main/webapp/` contains JSP pages, map and assistant scripts, and styles.
- `src/test/` contains tests for seasonal plan allocation and release validation.
