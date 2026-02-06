#!/bin/bash
# Check Java version and virtual threads support

echo "=== Java Version Check ==="
java -version

echo ""
echo "=== Checking for Java 21+ Virtual Threads Support ==="
java -XX:+UnlockDiagnosticVMOptions -XX:+PrintFlagsFinal -version 2>&1 | grep -i virtual || echo "Virtual threads info not available via flags"

echo ""
echo "=== Testing Virtual Thread Creation ==="
cat > /tmp/VThreadTest.java << 'EOF'
public class VThreadTest {
    public static void main(String[] args) throws Exception {
        Thread vt = Thread.startVirtualThread(() -> {
            System.out.println("Virtual thread running: " + Thread.currentThread());
        });
        vt.join();
        System.out.println("✅ Virtual threads are working!");
    }
}
EOF

javac /tmp/VThreadTest.java && java -cp /tmp VThreadTest
rm -f /tmp/VThreadTest.java /tmp/VThreadTest.class

echo ""
echo "=== Build Configuration ==="
grep -A 3 "java {" build.gradle
