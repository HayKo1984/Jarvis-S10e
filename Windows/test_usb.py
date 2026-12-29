import bridge,socket,json,threading,subprocess as sp,time
def send(key):
    with socket.create_connection(server.server_address,timeout=4) as c:
        c.sendall((json.dumps(dict(key=key,cmd="status"))+"\n").encode())
        return json.loads(c.recv(4096))["answer"]
server=bridge.Server()
threading.Thread(target=server.serve_forever,daemon=True).start()
assert "ungültig" in send("not-valid")
print("invalid PIN rejected")
bridge.adb("reverse","localabstract:jarvis_pc","tcp:"+str(server.server_address[1]))
try:
    def shell(action):return bridge.adb("shell",action)
    assert 'de.jarvis.lernmodus' in shell("dumpsys window | grep mCurrentFocus")
    import re
    def choose(text):
        xml=bridge.adb("exec-out","uiautomator","dump","/dev/tty")
        b=re.search('text="'+text+'".*?bounds="\\[([0-9]+),([0-9]+)',xml)
        assert b,text
        shell("input tap "+str(int(b[1])+23)+" "+str(int(b[2])+23)+"; sleep 1")
    choose("Werkzeuge")
    choose("Windows per USB")
    xml=bridge.adb("exec-out","uiautomator","dump","/dev/tty")
    import re
    bounds=re.search('text="16-stelliger Sitzungscode".*?bounds="\\[([0-9]+),([0-9]+)',xml)
    if not bounds:
        print("Pair dialog check", "KOPPELN" in xml)
        raise RuntimeError("no field")
    shell("input tap 200 "+str(int(bounds[2])+20)+"; sleep 1")
    shell("input text "+server.pin+"; sleep 0.3; input keyevent 4; sleep 1")
    xml=bridge.adb("exec-out","uiautomator","dump","/dev/tty")
    b=re.search('text="KOPPELN".*?bounds="\\[([0-9]+),([0-9]+)',xml)
    if not b:raise RuntimeError('button missing')
    shell("input tap "+str(int(b[1])+25)+" "+str(int(b[2])+24))
    cmd,reply=server.requests.get(timeout=8)
    assert cmd=="status"
    reply.put(bridge.status())
    time.sleep(2)
    assert 'Windows 11 Pro' in bridge.adb("exec-out","uiautomator","dump","/dev/tty")
    print("S10e USB Windows status verified")
finally:
    server.shutdown();server.server_close()
    bridge.adb("reverse","--remove","localabstract:jarvis_pc")
