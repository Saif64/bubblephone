# Senior engineer · bubblephone

**Tricky parts of slice 1:** starting the call screen over the lock screen; the timer (count from our own clock when the call becomes active, not `getConnectTimeMillis()`); audio routes (call endpoints from API 34, `setAudioRoute` before); turning the screen off at the ear.
