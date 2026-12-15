/*
 * Editor d'scripts Groovy amb Monaco (copiat pel build del dissenyador a /designer/monaco/vs) per als camps de text
 * dels scripts: Executar script, accions de tipus script (i el seu script de retrocés) i execució massiva.
 *
 *   heliumScriptEditor(textarea, {context: 'script' | 'retroces' | 'tasca', alcada: 260 | 'omplir'});
 *
 * 'tasca' és el de les tasques de script dels diagrames BPMN: les variables no declarades són avisos (poden ser dades
 * de l'expedient).
 *
 * Amb alcada 'omplir', l'editor ocupa fins a baix de la finestra (p. ex. en una modal maximitzada). Amb
 * maximitzable: true, un botó a la cantonada l'amplia a tota la finestra i el torna a la mida original (també Escape).
 *
 * El textarea es manté (amagat) i es va actualitzant, de manera que els formularis s'envien igual. L'autocompletat
 * (catàleg de ScriptEditorController) ofereix:
 *  - les variables de l'script, les variables locals i els mètodes dels seus tipus, també després d'una cadena de
 *    crides (heliumApi.getDocumentInfo(...).) i amb els mètodes que Groovy afegeix (each, collect...); el tipus
 *    d'una variable local es dedueix de la declaració (tipus, new, literal [], [:], "", cast, "as" o crida);
 *  - les classes d'ús habitual (col·leccions, dates, JSON, XML, HTTP), que s'importen si cal, i els seus mètodes
 *    estàtics (JsonOutput.toJson);
 *  - plantilles: col·leccions, bucles, JSON, XML i peticions REST i SOAP;
 *  - la documentació (script-docs.json, generat del Javadoc pel build del dissenyador), també en passar per sobre.
 * L'script es valida al servidor sense executar-lo (sintaxi, variables no definides i mètodes inexistents de les
 * variables de l'script) i els errors es marquen a l'editor.
 */
(function(window, $) {

	var contextPath = (function() {
		var script = document.querySelector('script[src*="/js/helium.scriptEditor.js"]');
		return script ? script.getAttribute('src').replace(/\/js\/helium\.scriptEditor\.js.*$/, '') : '';
	})();

	var PARAULES_CLAU = ['def', 'if', 'else', 'for', 'in', 'while', 'return', 'new', 'true', 'false', 'null',
		'try', 'catch', 'finally', 'throw', 'println', 'import', 'as', 'instanceof', 'switch', 'case', 'break',
		'continue'];

	/*
	 * Plantilles (snippets): col·leccions, bucles, JSON, XML i peticions REST i SOAP. Les classes de "importar"
	 * s'importen a dalt de l'script si encara no ho estan.
	 */
	var PLANTILLES = [
		{nom: 'llista', descripcio: 'Llista (ArrayList)', text: 'def ${1:llista} = [${2:1, 2, 3}]'},
		{nom: 'mapa', descripcio: 'Mapa (LinkedHashMap)', text: 'def ${1:mapa} = [${2:clau}: ${3:\'valor\'}]'},
		{nom: 'conjunt', descripcio: 'Conjunt sense repetits (Set)', text: 'def ${1:conjunt} = [${2:\'a\', \'b\'}] as Set'},
		{nom: 'array', descripcio: 'Array de mida fixa', text: '${1:String}[] ${2:valors} = [${3}] as ${1:String}[]'},
		{nom: 'each', descripcio: 'Recórrer una llista', text: '${1:llista}.each { ${2:element} ->\n\t$0\n}'},
		{nom: 'eachMapa', descripcio: 'Recórrer un mapa', text: '${1:mapa}.each { ${2:clau}, ${3:valor} ->\n\t$0\n}'},
		{nom: 'eachWithIndex', descripcio: 'Recórrer una llista amb l\'índex', text: '${1:llista}.eachWithIndex { ${2:element}, ${3:i} ->\n\t$0\n}'},
		{nom: 'collect', descripcio: 'Transformar cada element d\'una llista', text: 'def ${1:resultat} = ${2:llista}.collect { ${3:it} }'},
		{nom: 'findAll', descripcio: 'Filtrar una llista', text: 'def ${1:filtrats} = ${2:llista}.findAll { ${3:it} }'},
		{nom: 'for', descripcio: 'Bucle for-in', text: 'for (${1:element} in ${2:llista}) {\n\t$0\n}'},
		{nom: 'if', descripcio: 'Condició', text: 'if (${1:condicio}) {\n\t$0\n}'},
		{nom: 'ifelse', descripcio: 'Condició amb else', text: 'if (${1:condicio}) {\n\t$2\n} else {\n\t$0\n}'},
		{nom: 'trycatch', descripcio: 'Capturar errors', text: 'try {\n\t$1\n} catch (Exception e) {\n\t${0:throw new RuntimeException("Error: " + e.message, e)}\n}'},
		{nom: 'variable', descripcio: 'Llegir i modificar una dada de l\'expedient', text: 'def ${1:valor} = heliumApi.getVariable(\'${2:codi}\')\nheliumApi.setVariable(\'${2:codi}\', ${1:valor})'},
		{nom: 'jsonLlegir', descripcio: 'Text JSON a mapes i llistes', importar: ['groovy.json.JsonSlurper'],
			text: 'def ${1:dades} = new JsonSlurper().parseText(${2:text})'},
		{nom: 'jsonGenerar', descripcio: 'Mapes i llistes a text JSON', importar: ['groovy.json.JsonOutput'],
			text: 'def ${1:json} = JsonOutput.toJson(${2:[clau: \'valor\']})'},
		{nom: 'xmlLlegir', descripcio: 'Llegir un XML (GPath)', importar: ['groovy.xml.XmlSlurper'],
			text: 'def ${1:xml} = new XmlSlurper().parseText(${2:text})\ndef ${3:valor} = ${1:xml}.${4:element}.text()'},
		{nom: 'xmlGenerar', descripcio: 'Generar un XML', importar: ['groovy.xml.MarkupBuilder'],
			text: 'def escriptor = new StringWriter()\nnew MarkupBuilder(escriptor).${1:arrel} {\n\t${2:element}(${3:\'valor\'})\n}\ndef ${4:xml} = escriptor.toString()'},
		{nom: 'dataFormat', descripcio: 'Data a text', importar: ['java.text.SimpleDateFormat'],
			text: 'def ${1:text} = new SimpleDateFormat(\'${2:dd/MM/yyyy}\').format(${3:new Date()})'},
		{nom: 'dataLlegir', descripcio: 'Text a data', importar: ['java.text.SimpleDateFormat'],
			text: 'def ${1:data} = new SimpleDateFormat(\'${2:dd/MM/yyyy}\').parse(${3:text})'},
		{nom: 'restGet', descripcio: 'Petició REST GET amb resposta JSON',
			importar: ['java.net.http.HttpClient', 'java.net.http.HttpRequest', 'java.net.http.HttpResponse', 'java.time.Duration', 'groovy.json.JsonSlurper'],
			text: 'def client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()\n'
				+ 'def peticio = HttpRequest.newBuilder(URI.create(\'${1:https://servidor/api/recurs}\'))\n'
				+ '\t.header(\'Accept\', \'application/json\')\n'
				+ '\t.timeout(Duration.ofSeconds(30))\n'
				+ '\t.GET()\n'
				+ '\t.build()\n'
				+ 'def resposta = client.send(peticio, HttpResponse.BodyHandlers.ofString())\n'
				+ 'if (resposta.statusCode() != 200) {\n'
				+ '\tthrow new RuntimeException("Error " + resposta.statusCode() + ": " + resposta.body())\n'
				+ '}\n'
				+ 'def ${2:dades} = new JsonSlurper().parseText(resposta.body())\n$0'},
		{nom: 'restPost', descripcio: 'Petició REST POST amb cos i resposta JSON',
			importar: ['java.net.http.HttpClient', 'java.net.http.HttpRequest', 'java.net.http.HttpResponse', 'java.time.Duration', 'groovy.json.JsonOutput', 'groovy.json.JsonSlurper'],
			text: 'def cos = JsonOutput.toJson(${2:[clau: \'valor\']})\n'
				+ 'def client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()\n'
				+ 'def peticio = HttpRequest.newBuilder(URI.create(\'${1:https://servidor/api/recurs}\'))\n'
				+ '\t.header(\'Content-Type\', \'application/json\')\n'
				+ '\t.header(\'Accept\', \'application/json\')\n'
				+ '\t.timeout(Duration.ofSeconds(30))\n'
				+ '\t.POST(HttpRequest.BodyPublishers.ofString(cos))\n'
				+ '\t.build()\n'
				+ 'def resposta = client.send(peticio, HttpResponse.BodyHandlers.ofString())\n'
				+ 'if (resposta.statusCode() >= 300) {\n'
				+ '\tthrow new RuntimeException("Error " + resposta.statusCode() + ": " + resposta.body())\n'
				+ '}\n'
				+ 'def ${3:dades} = new JsonSlurper().parseText(resposta.body())\n$0'},
		{nom: 'restAutenticacio', descripcio: 'Capçalera d\'autenticació bàsica (per a HttpRequest.newBuilder)',
			text: '.header(\'Authorization\', \'Basic \' + \'${1:usuari}:${2:contrasenya}\'.bytes.encodeBase64().toString())'},
		{nom: 'soap', descripcio: 'Petició SOAP (sobre XML amb HttpURLConnection) i lectura de la resposta',
			importar: ['groovy.xml.XmlSlurper'],
			text: 'def sobre = """<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ns="${2:http://servei/namespace}">\n'
				+ '\t<soapenv:Header/>\n'
				+ '\t<soapenv:Body>\n'
				+ '\t\t<ns:${3:operacio}>\n'
				+ '\t\t\t<ns:${4:parametre}>${5:valor}</ns:${4:parametre}>\n'
				+ '\t\t</ns:${3:operacio}>\n'
				+ '\t</soapenv:Body>\n'
				+ '</soapenv:Envelope>"""\n'
				+ 'def connexio = (HttpURLConnection) new URL(\'${1:https://servidor/servei}\').openConnection()\n'
				+ 'connexio.requestMethod = \'POST\'\n'
				+ 'connexio.doOutput = true\n'
				+ 'connexio.connectTimeout = 10000\n'
				+ 'connexio.readTimeout = 30000\n'
				+ 'connexio.setRequestProperty(\'Content-Type\', \'text/xml; charset=UTF-8\')\n'
				+ 'connexio.setRequestProperty(\'SOAPAction\', \'${6}\')\n'
				+ 'connexio.outputStream.withWriter(\'UTF-8\') { it << sobre }\n'
				+ 'if (connexio.responseCode != 200) {\n'
				+ '\tthrow new RuntimeException("Error SOAP " + connexio.responseCode + ": " + connexio.errorStream?.getText(\'UTF-8\'))\n'
				+ '}\n'
				+ 'def resposta = new XmlSlurper().parseText(connexio.inputStream.getText(\'UTF-8\'))\n'
				+ 'def ${7:resultat} = resposta.Body.${3:operacio}Response.${8:element}.text()\n$0'}
	];

	var carregant = null;
	var documentacio = null;
	var catalegs = {};
	var catalegsPerModel = {};
	var proveidorRegistrat = false;

	/** Carrega Monaco una sola vegada (carregador AMD propi). */
	function carregarMonaco() {
		if (carregant) {
			return carregant;
		}
		carregant = $.Deferred();
		var base = contextPath + '/designer/monaco/vs';
		$.getScript(base + '/loader.js').done(function() {
			window.require.config({paths: {vs: base}});
			window.require(['vs/editor/editor.main', 'vs/basic-languages/java/java'], function() {
				// El carregador AMD de Monaco deixa "define.amd": els scripts UMD que es carreguin després (p. ex. el
				// contingut de pestanyes carregat per ajax) es registrarien com a mòduls en lloc de globals
				if (window.define && window.define.amd) {
					window.define.amd = undefined;
				}
				carregant.resolve(window.monaco);
			});
		}).fail(function() {
			carregant.reject();
		});
		return carregant;
	}

	function carregarCataleg(context) {
		if (!catalegs[context]) {
			catalegs[context] = $.getJSON(contextPath + '/scriptEditor/cataleg', {context: context});
		}
		return catalegs[context];
	}

	/** Javadoc dels tipus (script-docs.json, generat pel build del dissenyador); si no hi és, sense documentació. */
	function carregarDocumentacio() {
		if (!documentacio) {
			var resultat = $.Deferred();
			$.getJSON(contextPath + '/designer/script-docs.json')
				.done(function(dades) { resultat.resolve(dades); })
				.fail(function() { resultat.resolve({}); });
			documentacio = resultat.promise();
		}
		return documentacio;
	}

	/** Documentació en Markdown d'un membre (per nom i nombre de paràmetres). */
	function documentacioMembre(cataleg, tipus, membre) {
		membre.parametres = membre.parametres || [];
		var doc = ((cataleg.documentacio || {})[tipus] || {})[membre.nom + '/' + membre.parametres.length];
		if (!doc) {
			return null;
		}
		var text = doc.descripcio || '';
		var parametres = membre.parametres.filter(function(p) { return doc.parametres[p.nom]; });
		if (parametres.length) {
			text += '\n\n' + parametres.map(function(p) { return '- `' + p.nom + '`: ' + doc.parametres[p.nom]; }).join('\n');
		}
		if (doc.retorn) {
			text += '\n\n**Retorna:** ' + doc.retorn;
		}
		return text;
	}

	/** Substitueix els textos per "" i el contingut dels parèntesis (amb nivells) per res: a.b("x", f(1)).c → a.b().c */
	function simplificar(text) {
		var resultat = text.replace(/'(?:[^'\\]|\\.)*'|"(?:[^"\\]|\\.)*"/g, '""');
		var anterior;
		do {
			anterior = resultat;
			resultat = resultat.replace(/\([^()]*\)/g, '\u0001');
		} while (resultat !== anterior);
		return resultat.replace(/\u0001/g, '()');
	}

	/** Nom complet d'una classe del catàleg pel nom curt o complet, o null. */
	function classe(cataleg, nom) {
		if (cataleg.tipus[nom]) {
			return nom;
		}
		var trobada = cataleg.classes.filter(function(c) { return c.nom === nom; })[0];
		return trobada ? trobada.tipus : null;
	}

	/**
	 * Tipus d'una expressió simplificada: {tipus, estatic} o null. Arrels: variables de l'script, variables locals
	 * (tipus deduït de la declaració), classes (accés estàtic) i "new Classe()".
	 */
	function tipusExpressio(cataleg, locals, expressio) {
		var text = expressio.replace(/\s+/g, ' ').trim().replace(/\s*\.\s*/g, '.').replace(/\?\./g, '.');
		var actual = null;
		var nou = text.match(/^new ([\w.]+)\(\)(.*)$/);
		if (nou) {
			var tipusNou = classe(cataleg, nou[1]);
			if (!tipusNou) {
				return null;
			}
			actual = {tipus: tipusNou, estatic: false};
			text = nou[2].replace(/^\./, '');
		} else if (/^""/.test(text)) {
			actual = {tipus: 'java.lang.String', estatic: false};
			text = text.substring(2).replace(/^\./, '');
		}
		if (!/^(?:[A-Za-z_]\w*(?:\(\))?)?(?:\.[A-Za-z_]\w*(?:\(\))?)*$/.test(text)) {
			return null;
		}
		var parts = text ? text.split('.') : [];
		var i = 0;
		if (!actual) {
			var arrel = parts[0].replace('()', '');
			var variable = cataleg.variables.filter(function(v) { return v.nom === arrel; })[0];
			if (variable) {
				actual = {tipus: variable.tipus, estatic: false};
				i = 1;
			} else if (locals[arrel] !== undefined) {
				actual = locals[arrel] ? {tipus: locals[arrel], estatic: false} : null;
				i = 1;
			} else {
				// Classe pel nom curt o pel nom complet (java.net.URL): el prefix més llarg que és una classe
				for (var j = parts.length; j > 0 && !actual; j--) {
					var nomClasse = classe(cataleg, parts.slice(0, j).join('.'));
					if (nomClasse && parts[j - 1].indexOf('()') < 0) {
						actual = {tipus: nomClasse, estatic: true};
						i = j;
					}
				}
			}
		}
		for (; i < parts.length && actual; i++) {
			var nom = parts[i].replace('()', '');
			var info = cataleg.tipus[actual.tipus] || {membres: [], classesInternes: {}};
			if (actual.estatic && (info.classesInternes || {})[nom] && parts[i].indexOf('()') < 0) {
				actual = {tipus: info.classesInternes[nom], estatic: true};
				continue;
			}
			var crida = parts[i].indexOf('()') >= 0;
			var candidats = info.membres.filter(function(m) {
				return m.nom === nom || (!crida && m.parametres.length === 0
						&& (m.nom === 'get' + nom.charAt(0).toUpperCase() + nom.substring(1) || m.nom === 'is' + nom.charAt(0).toUpperCase() + nom.substring(1)));
			});
			var membre = candidats.filter(function(m) { return m.retornTipus; })[0];
			actual = membre ? {tipus: membre.retornTipus, estatic: false} : null;
		}
		return actual;
	}

	/** Tipus del valor assignat a una variable (literals, new, cast, "as" i cadenes de crides). */
	function tipusValor(cataleg, locals, valor) {
		var text = simplificar(valor).trim().replace(/;$/, '').trim();
		var com = text.match(/\bas ([\w.]+)(\[\])?$/);
		if (com) {
			return com[2] ? null : classe(cataleg, com[1] === 'Set' ? 'java.util.Set' : com[1]);
		}
		var cast = text.match(/^\(\s*([\w.]+)\s*\)\s*(.*)$/);
		if (cast) {
			return classe(cataleg, cast[1]);
		}
		if (/^\[\s*:\s*\]/.test(text) || /^\[\s*(?:[\w$]+|"")\s*:/.test(text)) {
			return 'java.util.LinkedHashMap';
		}
		if (/^\[/.test(text)) {
			return 'java.util.ArrayList';
		}
		if (/^""$/.test(text) || /^""\s*\+/.test(text)) {
			return 'java.lang.String';
		}
		if (/^-?\d+\.\d+$/.test(text)) {
			return 'java.math.BigDecimal';
		}
		if (/^-?\d+$/.test(text)) {
			return 'java.lang.Integer';
		}
		if (/^(true|false)$/.test(text)) {
			return 'java.lang.Boolean';
		}
		var resultat = tipusExpressio(cataleg, locals, text);
		return resultat && !resultat.estatic ? resultat.tipus : null;
	}

	/**
	 * Variables locals declarades fins a la línia indicada, amb el tipus deduït (null si no se sap): declaracions amb
	 * tipus, assignacions (def x = ...), catch i paràmetres de bucles for.
	 */
	function variablesLocals(cataleg, model, finsLinia) {
		var locals = {};
		for (var numero = 1; numero <= finsLinia; numero++) {
			var linia = model.getLineContent(numero);
			var m;
			var captura = /catch\s*\(\s*([\w.]+)\s+(\w+)\s*\)/g;
			while ((m = captura.exec(linia)) !== null) {
				locals[m[2]] = classe(cataleg, m[1]);
			}
			var bucle = linia.match(/for\s*\(\s*(?:def\s+|([\w.]+)\s+)?(\w+)\s+in\b/);
			if (bucle) {
				locals[bucle[2]] = bucle[1] ? classe(cataleg, bucle[1]) : null;
			}
			var tipada = linia.match(/^\s*(?:final\s+)?([A-Z][\w.]*)(?:<.*>)?(\[\])?\s+(\w+)\s*(?:=(?!=)\s*(.*))?$/);
			if (tipada && tipada[1] !== 'new') {
				locals[tipada[3]] = tipada[2] ? null : classe(cataleg, tipada[1]);
				continue;
			}
			var assignacio = linia.match(/^\s*(?:(def|var|final)\s+)?(\w+)\s*=(?!=)\s*(.+)$/);
			if (assignacio && (assignacio[1] || locals[assignacio[2]] === undefined || locals[assignacio[2]] === null)) {
				locals[assignacio[2]] = tipusValor(cataleg, locals, assignacio[3]);
			}
			var declarades = linia.match(/^\s*def\s+(\w+)\s*;?\s*$/);
			if (declarades) {
				locals[declarades[1]] = null;
			}
		}
		return locals;
	}

	/** Tipus de l'expressió que acaba just abans de la posició (cadena de crides seguida d'un punt), o null. */
	function tipusAbansDelPunt(cataleg, model, posicio, abans) {
		var text = simplificar(abans).replace(/\s*\??\.\s*$/, '');
		var cadena = text.match(/(?:\bnew\s+[\w.]+\s*\(\)|""|[A-Za-z_]\w*(?:\(\))?)(?:\s*\??\.\s*[A-Za-z_]\w*(?:\(\))?)*$/);
		if (!cadena) {
			return null;
		}
		var locals = variablesLocals(cataleg, model, posicio.lineNumber - 1);
		return tipusExpressio(cataleg, locals, cadena[0]);
	}

	function signatura(membre) {
		return (membre.estatic ? 'static ' : '') + membre.nom + '(' + membre.parametres.map(function(p) {
			return p.tipus + ' ' + p.nom;
		}).join(', ') + '): ' + membre.retorn;
	}

	/** Edicions per importar les classes que falten (després de les importacions existents o a dalt de tot). */
	function importacions(model, classes) {
		var text = model.getValue();
		var falten = (classes || []).filter(function(nom) {
			var paquet = nom.substring(0, nom.lastIndexOf('.'));
			var escapat = function(t) { return t.replace(/\./g, '\\.'); };
			return !new RegExp('^\\s*import\\s+(' + escapat(nom) + '|' + escapat(paquet) + '\\.\\*)\\s*;?\\s*$', 'm').test(text);
		});
		if (!falten.length) {
			return [];
		}
		var linia = 1;
		for (var i = 1; i <= model.getLineCount(); i++) {
			if (/^\s*import\s/.test(model.getLineContent(i))) {
				linia = i + 1;
			}
		}
		return [{
			range: {startLineNumber: linia, startColumn: 1, endLineNumber: linia, endColumn: 1},
			text: falten.map(function(nom) { return 'import ' + nom + '\n'; }).join('')
		}];
	}

	function registrarProveidor(monaco) {
		if (proveidorRegistrat) {
			return;
		}
		proveidorRegistrat = true;
		var Tipus = monaco.languages.CompletionItemKind;
		monaco.languages.registerCompletionItemProvider('java', {
			triggerCharacters: ['.'],
			provideCompletionItems: function(model, posicio) {
				var cataleg = catalegsPerModel[model.uri.toString()];
				if (!cataleg) {
					return {suggestions: []};
				}
				var paraula = model.getWordUntilPosition(posicio);
				var rang = new monaco.Range(posicio.lineNumber, paraula.startColumn, posicio.lineNumber, paraula.endColumn);
				var abans = model.getValueInRange(new monaco.Range(posicio.lineNumber, 1, posicio.lineNumber, paraula.startColumn));
				if (/^\s*import\s+[\w.]*$/.test(abans)) {
					return {suggestions: cataleg.classes.map(function(c) {
						return {label: c.tipus, kind: Tipus.Class, insertText: c.tipus,
							range: new monaco.Range(posicio.lineNumber, abans.indexOf('import') + 7, posicio.lineNumber, paraula.endColumn)};
					})};
				}
				if (/\.\s*$/.test(abans)) {
					var resultat = tipusAbansDelPunt(cataleg, model, posicio, abans);
					var info = resultat ? cataleg.tipus[resultat.tipus] : null;
					if (!info) {
						return {suggestions: []};
					}
					var suggeriments = info.membres.filter(function(membre) {
						return !!membre.estatic === resultat.estatic;
					}).map(function(membre) {
						var snippet = membre.nom + '(' + membre.parametres.map(function(p, i) {
							return /^Closure\b/.test(p.tipus) ? '{ ${' + (i + 1) + '} }' : '${' + (i + 1) + ':' + p.nom + '}';
						}).join(', ') + ')';
						var doc = documentacioMembre(cataleg, resultat.tipus, membre);
						return {
							label: {label: membre.nom, detail: '(' + membre.parametres.map(function(p) { return p.nom; }).join(', ') + ')',
								description: membre.retorn},
							filterText: membre.nom,
							// Primer els de la classe i després els de Groovy (GDK)
							sortText: (membre.gdk ? 'b' : 'a') + membre.nom + '/' + membre.parametres.length,
							kind: membre.gdk ? Tipus.Function : Tipus.Method,
							detail: signatura(membre) + (membre.gdk ? '  (Groovy)' : ''),
							documentation: doc ? {value: doc} : undefined,
							insertText: snippet,
							insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
							range: rang
						};
					});
					if (resultat.estatic) {
						$.each(info.classesInternes || {}, function(nom, tipus) {
							suggeriments.push({label: nom, kind: Tipus.Class, detail: tipus.replace('$', '.'), insertText: nom, range: rang});
						});
					}
					return {suggestions: suggeriments};
				}
				var suggeriments = cataleg.variables.map(function(variable) {
					return {
						label: variable.nom,
						kind: Tipus.Variable,
						detail: (cataleg.tipus[variable.tipus] || {}).nom,
						sortText: '0' + variable.nom,
						insertText: variable.nom,
						range: rang
					};
				});
				$.each(variablesLocals(cataleg, model, posicio.lineNumber - 1), function(nom, tipus) {
					if (!cataleg.variables.some(function(v) { return v.nom === nom; })) {
						suggeriments.push({label: nom, kind: Tipus.Variable, detail: tipus ? (cataleg.tipus[tipus] || {}).nom : 'def',
							sortText: '0' + nom, insertText: nom, range: rang});
					}
				});
				PARAULES_CLAU.forEach(function(paraulaClau) {
					suggeriments.push({label: paraulaClau, kind: Tipus.Keyword, insertText: paraulaClau, sortText: '2' + paraulaClau, range: rang});
				});
				cataleg.classes.forEach(function(c) {
					suggeriments.push({
						label: {label: c.nom, description: c.tipus},
						filterText: c.nom,
						kind: Tipus.Class,
						detail: c.tipus + (c.importar ? ' (s\'importarà)' : ''),
						sortText: '1' + c.nom,
						insertText: c.nom,
						additionalTextEdits: c.importar ? importacions(model, [c.tipus]) : [],
						range: rang
					});
				});
				PLANTILLES.forEach(function(plantilla) {
					suggeriments.push({
						label: {label: plantilla.nom, description: plantilla.descripcio},
						filterText: plantilla.nom,
						kind: Tipus.Snippet,
						detail: plantilla.descripcio,
						documentation: {value: '```groovy\n' + plantilla.text.replace(/\$\{\d+:([^}]*)\}/g, '$1').replace(/\$\{?\d+\}?/g, '') + '\n```'},
						sortText: '3' + plantilla.nom,
						insertText: plantilla.text,
						insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
						additionalTextEdits: importacions(model, plantilla.importar),
						range: rang
					});
				});
				return {suggestions: suggeriments};
			}
		});
		// En passar per sobre d'un mètode: signatura i documentació (totes les variants si està sobrecarregat); sobre
		// una variable local, el tipus deduït
		monaco.languages.registerHoverProvider('java', {
			provideHover: function(model, posicio) {
				var cataleg = catalegsPerModel[model.uri.toString()];
				var paraula = model.getWordAtPosition(posicio);
				if (!cataleg || !paraula) {
					return null;
				}
				var rang = new monaco.Range(posicio.lineNumber, paraula.startColumn, posicio.lineNumber, paraula.endColumn);
				var abans = model.getValueInRange(new monaco.Range(posicio.lineNumber, 1, posicio.lineNumber, paraula.startColumn));
				if (!/\.\s*$/.test(abans)) {
					var locals = variablesLocals(cataleg, model, model.getLineCount());
					if (locals[paraula.word]) {
						return {range: rang, contents: [{value: '```java\n' + (cataleg.tipus[locals[paraula.word]] || {}).nom + ' ' + paraula.word + '\n```'}]};
					}
					return null;
				}
				var resultat = tipusAbansDelPunt(cataleg, model, posicio, abans);
				var info = resultat ? cataleg.tipus[resultat.tipus] : null;
				var membres = info ? info.membres.filter(function(m) { return m.nom === paraula.word; }) : [];
				if (!membres.length) {
					return null;
				}
				return {
					range: rang,
					contents: [].concat.apply([], membres.slice(0, 8).map(function(membre) {
						var doc = documentacioMembre(cataleg, resultat.tipus, membre);
						return [{value: '```java\n' + signatura(membre) + '\n```'}].concat(doc ? [{value: doc}] : []);
					}))
				};
			}
		});
	}

	/*
	 * Si la pàgina és dins d'una modal (iframe), en maximitzar l'editor també s'amplia la modal a tota la finestra i
	 * en restaurar-lo es torna a la mida que tenia.
	 */
	function maximitzarModal(maximitzat) {
		var iframe = window.frameElement;
		if (!iframe || !window.parent.jQuery) {
			return;
		}
		var $p = window.parent.jQuery;
		var $iframe = $p(iframe);
		var $dialog = $iframe.closest('.modal-dialog');
		var $cos = $iframe.closest('.modal-body');
		if ($dialog.length == 0) {
			return;
		}
		var elements = [$dialog, $cos, $iframe];
		if (maximitzat) {
			$.each(elements, function(i, $element) {
				$element.data('estil-script-editor', $element.attr('style') || '');
			});
			var alcadaFinestra = window.parent.innerHeight;
			var capPeu = $dialog.find('.modal-header').outerHeight() + $dialog.find('.modal-footer').outerHeight();
			var alcadaCos = alcadaFinestra - 20 - capPeu - 2;
			$dialog.css({width: 'calc(100vw - 20px)', margin: '10px auto'});
			$cos.css({height: alcadaCos + 'px', maxHeight: alcadaCos + 'px'});
			$iframe.css({height: alcadaCos + 'px', minHeight: alcadaCos + 'px'});
		} else {
			$.each(elements, function(i, $element) {
				if ($element.data('estil-script-editor') !== undefined) {
					$element.attr('style', $element.data('estil-script-editor'));
					$element.removeData('estil-script-editor');
				}
			});
		}
	}

	window.heliumScriptEditor = function(textarea, opcions) {
		opcions = $.extend({context: 'script', alcada: 260}, opcions);
		var $textarea = $(textarea);
		if ($textarea.length == 0 || $textarea.data('script-editor')) {
			return;
		}
		$textarea.data('script-editor', true);
		$.when(carregarMonaco(), carregarCataleg(opcions.context), carregarDocumentacio()).done(function(monaco, respostaCataleg, docs) {
			var cataleg = $.extend({}, $.isArray(respostaCataleg) ? respostaCataleg[0] : respostaCataleg, {documentacio: docs});
			$.each(cataleg.tipus, function(nom, tipus) {
				$.each(tipus.membres, function(i, membre) {
					membre.parametres = membre.parametres || [];
				});
			});
			registrarProveidor(monaco);
			var omplir = opcions.alcada === 'omplir';
			var $contenidor = $('<div class="script-editor"></div>').css('height', omplir ? '300px' : opcions.alcada + 'px');
			var $marc = $('<div class="script-editor-marc"></div>').append($contenidor);
			$textarea.after($marc).hide();
			// Monaco no mostra el placeholder del textarea: es mostra com a ajuda sota l'editor
			if ($textarea.attr('placeholder') && $textarea.attr('placeholder') != $textarea.closest('.form-group').find('label').first().text().trim()) {
				$marc.after($('<p class="help-block script-editor-ajuda"></p>').text($textarea.attr('placeholder')));
			}
			var editor = monaco.editor.create($contenidor[0], {
				value: $textarea.val() || '',
				language: 'java',
				automaticLayout: true,
				minimap: {enabled: false},
				scrollBeyondLastLine: false,
				fontSize: 13,
				tabSize: 4,
				insertSpaces: false,
				wordBasedSuggestions: 'off',
				fixedOverflowWidgets: true
			});
			catalegsPerModel[editor.getModel().uri.toString()] = cataleg;
			if (omplir) {
				var ajustar = function() {
					// Espai ocupat per sota de l'editor (marges, ajuda...), perquè la pàgina no faci scroll
					var sota = document.body.getBoundingClientRect().bottom + window.pageYOffset
							- ($contenidor.offset().top + $contenidor.outerHeight());
					var alcada = $(window).height() - $contenidor.offset().top - Math.max(0, sota) - 2;
					$contenidor.css('height', Math.max(200, alcada) + 'px');
				};
				ajustar();
				$(window).on('resize', ajustar);
			}
			if (opcions.maximitzable) {
				var $boto = $('<button type="button" class="btn btn-default btn-xs script-editor-maximitzar"><span class="fa fa-expand"></span></button>')
					.attr('title', opcions.textMaximitzar || 'Maximitzar l\'editor');
				var canviar = function(maximitzat) {
					maximitzarModal(maximitzat);
					$marc.toggleClass('maximitzat', maximitzat);
					$('body').toggleClass('script-editor-obert', maximitzat);
					$('.fa', $boto).toggleClass('fa-expand', !maximitzat).toggleClass('fa-compress', maximitzat);
					$boto.attr('title', maximitzat ? (opcions.textRestaurar || 'Restaurar la mida') : (opcions.textMaximitzar || 'Maximitzar l\'editor'));
					editor.layout();
					editor.focus();
				};
				$boto.on('click', function() {
					canviar(!$marc.hasClass('maximitzat'));
				});
				editor.addCommand(monaco.KeyCode.Escape, function() {
					canviar(false);
				}, '!suggestWidgetVisible && !findWidgetVisible');
				$marc.append($boto);
			}
			// Validació de la sintaxi al servidor (sense executar l'script), una estona després de deixar d'escriure
			var temporitzador;
			var peticio = 0;
			var validar = function() {
				var numero = ++peticio;
				$.post(contextPath + '/scriptEditor/validar', {script: editor.getValue(), context: opcions.context}).done(function(errors) {
					if (numero !== peticio || !editor.getModel()) {
						return;
					}
					monaco.editor.setModelMarkers(editor.getModel(), 'groovy', (errors || []).map(function(error) {
						return {
							startLineNumber: error.linia,
							startColumn: error.columna,
							endLineNumber: error.liniaFi,
							endColumn: error.columnaFi,
							message: error.missatge,
							severity: error.avis ? monaco.MarkerSeverity.Warning : monaco.MarkerSeverity.Error
						};
					}));
				});
			};
			if (editor.getValue().trim()) {
				validar();
			}
			// Si el valor del textarea canvia per fora (desfer, un altre element al panell), l'editor el torna a agafar
			$textarea.data('script-editor-sincronitzar', function() {
				if (editor.getModel() && $textarea.val() !== editor.getValue()) {
					editor.setValue($textarea.val() || '');
				}
			});
			editor.onDidChangeModelContent(function() {
				clearTimeout(temporitzador);
				temporitzador = setTimeout(validar, 500);
				if ($textarea.val() === editor.getValue()) {
					// Canvi que ve del textarea (sincronitzar): no cal tornar-lo a notificar
					return;
				}
				$textarea.val(editor.getValue()).trigger('change');
				// Esdeveniment natiu per als components que no fan servir jQuery (panell de propietats de l'editor BPMN)
				$textarea.get(0).dispatchEvent(new Event('input', {bubbles: true}));
			});
		}).fail(function() {
			// Sense Monaco (p. ex. build sense el frontend) es continua fent servir el textarea
			$textarea.data('script-editor', false);
		});
	};

})(window, jQuery);
