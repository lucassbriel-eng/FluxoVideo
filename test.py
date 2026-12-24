import json
exec(json.load(open("central.json"))["Resources"]["Bridge"]["Properties"]["Code"]["ZipFile"])
class T:
 def put_item(self,Item):self.item=Item
 def get_item(self,**kw):return {"Item":self.item}
t=T();env={"KEY":"abc","SKILL":"dev"}
for intent in json.load(open("skill.json"))["interactionModel"]["languageModel"]["intents"][:4]:
 n=intent["name"]
 e={"context":{"System":{"application":{"applicationId":"dev"}}},"request":{"type":"IntentRequest","intent":{"name":n,"slots":{"termo":{"value":"teste"}}}}}
 dispatch(e,t,env)
 assert dispatch({"requestContext":{}},t,env)["statusCode"]==403
 p={"requestContext":{},"headers":{"authorization":"Bearer abc"}}
 assert json.loads(dispatch(p,t,env)["body"])["kind"]==n.lower()
 t.item["exp"]=0
 assert dispatch(p,t,env)["statusCode"]==204
 print(n,"OK")