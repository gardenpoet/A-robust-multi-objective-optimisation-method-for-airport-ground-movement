# load the segment database
import json

with open("segmentDict_ARR_withSP2.json", "r") as json_file:
    segmentDict_ARR = json.load(json_file)
with open("segmentDict_DEP_withSP2.json", "r") as json_file:
    segmentDict_DEP = json.load(json_file)

t = 1
# import json

def extract_key_value_pairs(file_path):
    with open(file_path, 'r', encoding='utf-8') as f:
        # Read the entire file content
        data = f.read()  # Read all content from the file
        try:
            json_object = json.loads(data)  # Parse the string as a JSON object
            return json_object  # Return the parsed dictionary
        except json.JSONDecodeError as e:
            print(f"Error decoding JSON: {e}")  # Print error message if JSON decoding fails
            return None

# Example usage
file_path = 'segmentDict_ARR_withSP_0.0025.json'  # Replace with the path to your JSON file
key_value_pairs = extract_key_value_pairs(file_path)

# Print the extracted key-value pairs
if key_value_pairs:
    for key, value in key_value_pairs.items():
        if '190x' in key:
            dd = 1
            print(f"{key}: {value}")  # Print each key and its corresponding value








