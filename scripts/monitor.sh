#!/bin/bash
# Monitor BusyBee output and system stats

BASEPATH=${1:-/tmp/busybee}

echo "Monitoring BusyBee at: $BASEPATH"
echo "Press Ctrl+C to stop"
echo ""

while true; do
    clear
    echo "=== BusyBee Monitor ($(date)) ==="
    echo ""
    
    if [ -f "$BASEPATH/stats.txt" ]; then
        echo "--- Latest Stats ---"
        tail -20 "$BASEPATH/stats.txt"
    else
        echo "No stats file found at $BASEPATH/stats.txt"
    fi
    
    echo ""
    if [ -f "$BASEPATH/hightemp.txt" ]; then
        echo "--- High Temperature Log ---"
        tail -5 "$BASEPATH/hightemp.txt"
    fi
    
    sleep 5
done
