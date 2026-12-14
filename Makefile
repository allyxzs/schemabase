# SchemaBase — verificação local
.PHONY: verify test demo

verify: test
	@echo "== CLI demo (smoke) =="
	java --module-path "$$(find ~/.m2/repository/org/openjfx ~/.m2/repository/com/github/jsqlparser -name '*.jar' 2>/dev/null | tr '\n' ':')target/classes" \
		-m com.schemabase/com.schemabase.Launcher demo > /dev/null
	@echo "verify OK"

test:
	mvn -B test

demo:
	mvn -B -q compile
	java --module-path "$$(find ~/.m2/repository/org/openjfx ~/.m2/repository/com/github/jsqlparser -name '*.jar' 2>/dev/null | tr '\n' ':')target/classes" \
		-m com.schemabase/com.schemabase.Launcher demo
